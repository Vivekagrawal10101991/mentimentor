package com.mentormarketplace.payment.cashfree;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mentormarketplace.payment.cashfree.dto.CashfreeCreateOrderRequest;
import com.mentormarketplace.payment.cashfree.dto.CashfreeCreateRefundRequest;
import com.mentormarketplace.payment.cashfree.dto.CashfreeCreateVendorRequest;
import com.mentormarketplace.payment.cashfree.dto.CashfreeOrderResponse;
import com.mentormarketplace.payment.cashfree.dto.CashfreeRefundResponse;
import com.mentormarketplace.payment.cashfree.dto.CashfreeVendorResponse;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Thin HTTP client for Cashfree PG + Easy Split (API version from config, default 2026-01-01).
 */
@Component
public class CashfreeApiClient {

    private static final Logger log = LoggerFactory.getLogger(CashfreeApiClient.class);

    private final CashfreeProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public CashfreeApiClient(CashfreeProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public CashfreeOrderResponse createOrder(CashfreeCreateOrderRequest request, String idempotencyKey) {
        requireConfigured();
        return post("/orders", request, CashfreeOrderResponse.class, idempotencyKey);
    }

    public CashfreeOrderResponse getOrder(String orderId) {
        requireConfigured();
        return get("/orders/" + orderId, CashfreeOrderResponse.class);
    }

    public CashfreeVendorResponse createVendor(CashfreeCreateVendorRequest request, String idempotencyKey) {
        requireConfigured();
        return post("/easy-split/vendors", request, CashfreeVendorResponse.class, idempotencyKey);
    }

    public CashfreeVendorResponse getVendor(String vendorId) {
        requireConfigured();
        return get("/easy-split/vendors/" + vendorId, CashfreeVendorResponse.class);
    }

    public CashfreeRefundResponse createRefund(String orderId, CashfreeCreateRefundRequest request, String idempotencyKey) {
        requireConfigured();
        return post("/orders/" + orderId + "/refunds", request, CashfreeRefundResponse.class, idempotencyKey);
    }

    public JsonNode getOrderPayments(String orderId) {
        requireConfigured();
        String body = getRaw("/orders/" + orderId + "/payments");
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new CashfreeApiException("Failed to parse Cashfree payments response", ex);
        }
    }

    private void requireConfigured() {
        if (!properties.isConfigured()) {
            throw new CashfreeApiException("Cashfree is not configured (set CASHFREE_APP_ID and CASHFREE_SECRET_KEY)");
        }
    }

    private <T> T post(String path, Object body, Class<T> type, String idempotencyKey) {
        try {
            String response = restClient.post()
                    .uri(properties.baseUrl() + path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(this::applyAuthHeaders)
                    .header("x-idempotency-key", idempotencyKey == null ? UUID.randomUUID().toString() : idempotencyKey)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            return objectMapper.readValue(response, type);
        } catch (RestClientResponseException ex) {
            log.warn("Cashfree POST {} failed: status={} body={}", path, ex.getStatusCode().value(), safeBody(ex));
            throw new CashfreeApiException(
                    "Cashfree API error on " + path + ": " + ex.getStatusCode().value(),
                    ex.getStatusCode().value()
            );
        } catch (CashfreeApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new CashfreeApiException("Cashfree API call failed: " + path, ex);
        }
    }

    private <T> T get(String path, Class<T> type) {
        try {
            String response = getRaw(path);
            return objectMapper.readValue(response, type);
        } catch (CashfreeApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new CashfreeApiException("Cashfree API call failed: " + path, ex);
        }
    }

    private String getRaw(String path) {
        try {
            return restClient.get()
                    .uri(properties.baseUrl() + path)
                    .headers(this::applyAuthHeaders)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException ex) {
            log.warn("Cashfree GET {} failed: status={} body={}", path, ex.getStatusCode().value(), safeBody(ex));
            throw new CashfreeApiException(
                    "Cashfree API error on " + path + ": " + ex.getStatusCode().value(),
                    ex.getStatusCode().value()
            );
        }
    }

    private void applyAuthHeaders(org.springframework.http.HttpHeaders headers) {
        headers.set("x-client-id", properties.appId());
        headers.set("x-client-secret", properties.secretKey());
        headers.set("x-api-version", properties.apiVersion());
        headers.set("x-request-id", UUID.randomUUID().toString());
        headers.setAccept(MediaType.parseMediaTypes(MediaType.APPLICATION_JSON_VALUE));
    }

    private static String safeBody(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (body == null) {
            return "";
        }
        return body.length() > 500 ? body.substring(0, 500) + "…" : body;
    }
}
