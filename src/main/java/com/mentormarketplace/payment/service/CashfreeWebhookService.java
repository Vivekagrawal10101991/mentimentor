package com.mentormarketplace.payment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.payment.cashfree.CashfreeApiClient;
import com.mentormarketplace.payment.cashfree.CashfreeApiException;
import com.mentormarketplace.payment.cashfree.CashfreeProperties;
import com.mentormarketplace.payment.cashfree.CashfreeWebhookSignatureVerifier;
import com.mentormarketplace.payment.cashfree.dto.CashfreeOrderResponse;
import com.mentormarketplace.payment.model.PaymentProviderEvent;
import com.mentormarketplace.payment.payout.MarketplacePayoutService;
import com.mentormarketplace.payment.repository.PaymentProviderEventRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CashfreeWebhookService {

    private static final Logger log = LoggerFactory.getLogger(CashfreeWebhookService.class);
    private static final String PROVIDER = "cashfree";

    private final CashfreeWebhookSignatureVerifier signatureVerifier;
    private final CashfreeProperties cashfreeProperties;
    private final CashfreeApiClient cashfreeApiClient;
    private final PaymentRepository paymentRepository;
    private final PaymentProviderEventRepository eventRepository;
    private final PaymentFulfillmentService paymentFulfillmentService;
    private final MarketplacePayoutService marketplacePayoutService;
    private final ObjectMapper objectMapper;

    public CashfreeWebhookService(
            CashfreeWebhookSignatureVerifier signatureVerifier,
            CashfreeProperties cashfreeProperties,
            CashfreeApiClient cashfreeApiClient,
            PaymentRepository paymentRepository,
            PaymentProviderEventRepository eventRepository,
            PaymentFulfillmentService paymentFulfillmentService,
            MarketplacePayoutService marketplacePayoutService,
            ObjectMapper objectMapper
    ) {
        this.signatureVerifier = signatureVerifier;
        this.cashfreeProperties = cashfreeProperties;
        this.cashfreeApiClient = cashfreeApiClient;
        this.paymentRepository = paymentRepository;
        this.eventRepository = eventRepository;
        this.paymentFulfillmentService = paymentFulfillmentService;
        this.marketplacePayoutService = marketplacePayoutService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void handle(String signature, String timestamp, String rawBody) {
        if (!cashfreeProperties.isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cashfree not configured");
        }
        if (!signatureVerifier.verify(signature, timestamp, rawBody)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid webhook signature");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook JSON");
        }

        String type = text(root, "type");
        if (type == null) {
            type = text(root, "event");
        }
        String eventId = resolveEventId(root, type, timestamp, rawBody);

        if (eventRepository.existsByProviderAndEventId(PROVIDER, eventId)) {
            log.info("Ignoring duplicate Cashfree webhook eventId={}", eventId);
            return;
        }

        Payment payment = null;
        String orderId = extractOrderId(root);
        if (orderId != null) {
            payment = paymentRepository.findByProviderOrderId(orderId)
                    .or(() -> paymentRepository.findByPaymentReference(orderId))
                    .orElse(null);
        }

        String normalizedType = type == null ? "" : type.toUpperCase(Locale.ROOT);
        try {
            if (normalizedType.contains("VENDOR_STATUS")) {
                String vendorId = extractVendorId(root);
                String status = extractVendorStatus(root);
                if (vendorId != null && status != null) {
                    marketplacePayoutService.applyVendorStatusFromWebhook(vendorId, status);
                }
            } else if (isSuccessEvent(normalizedType, root)) {
                handlePaymentSuccess(payment, orderId, root);
            } else if (isFailureEvent(normalizedType)) {
                if (payment != null) {
                    paymentFulfillmentService.markFailed(
                            payment.getId(),
                            "Cashfree payment failed",
                            extractPaymentStatus(root)
                    );
                }
            } else if (isUserDroppedOrCancelled(normalizedType)) {
                if (payment != null) {
                    paymentFulfillmentService.markCancelled(payment.getId(), normalizedType);
                }
            } else {
                log.info("Unhandled Cashfree webhook type={} orderId={}", type, orderId);
            }
        } finally {
            PaymentProviderEvent event = new PaymentProviderEvent();
            event.setProvider(PROVIDER);
            event.setEventId(eventId);
            event.setEventType(type == null ? "UNKNOWN" : type);
            event.setPayment(payment);
            event.setProviderOrderId(orderId);
            event.setPayloadDigest(sha256Hex(rawBody));
            event.setProcessingStatus("PROCESSED");
            eventRepository.save(event);
        }
    }

    private void handlePaymentSuccess(Payment payment, String orderId, JsonNode root) {
        if (payment == null) {
            log.warn("Cashfree success webhook for unknown orderId={}", orderId);
            return;
        }
        if (payment.getStatus().isTerminalPaid()) {
            return;
        }
        // Re-verify with Cashfree — never trust webhook payload alone for money movement.
        if (orderId != null && cashfreeProperties.isConfigured()) {
            try {
                CashfreeOrderResponse order = cashfreeApiClient.getOrder(orderId);
                String status = order.orderStatus() == null ? "" : order.orderStatus().toUpperCase(Locale.ROOT);
                if (!"PAID".equals(status)) {
                    log.warn("Webhook success but order status={} for {}", status, orderId);
                    return;
                }
            } catch (CashfreeApiException ex) {
                log.warn("Could not re-verify Cashfree order {}: {}", orderId, ex.getMessage());
                return;
            }
        }
        paymentFulfillmentService.markPaid(
                payment.getId(),
                extractPaymentId(root),
                extractPaymentStatus(root),
                extractPaymentId(root)
        );
    }

    private static boolean isSuccessEvent(String type, JsonNode root) {
        if (type.contains("PAYMENT_SUCCESS")
                || (type.contains("PAYMENT_CHARGES") && type.contains("SUCCESS"))) {
            return true;
        }
        if (type.contains("ORDER_PAID")) {
            return true;
        }
        String paymentStatus = extractPaymentStatus(root);
        return paymentStatus != null && "SUCCESS".equalsIgnoreCase(paymentStatus);
    }

    private static boolean isFailureEvent(String type) {
        return type.contains("PAYMENT_FAILED") || type.contains("PAYMENT_FAILURE");
    }

    private static boolean isUserDroppedOrCancelled(String type) {
        return type.contains("PAYMENT_USER_DROPPED") || type.contains("ORDER_FAILED");
    }

    private static String resolveEventId(JsonNode root, String type, String timestamp, String rawBody) {
        String id = text(root, "event_time");
        if (id == null) {
            JsonNode data = root.path("data");
            id = text(data.path("payment"), "cf_payment_id");
            if (id == null) {
                id = text(data.path("order"), "order_id");
            }
        }
        if (id == null) {
            id = sha256Hex(timestamp + "|" + (type == null ? "" : type) + "|" + rawBody).substring(0, 48);
        } else {
            id = (type == null ? "evt" : type) + ":" + id;
        }
        return id.length() > 120 ? id.substring(0, 120) : id;
    }

    private static String extractOrderId(JsonNode root) {
        JsonNode data = root.path("data");
        String orderId = text(data.path("order"), "order_id");
        if (orderId == null) {
            orderId = text(data.path("payment"), "order_id");
        }
        if (orderId == null) {
            orderId = text(root, "order_id");
        }
        return orderId;
    }

    private static String extractPaymentId(JsonNode root) {
        return Optional.ofNullable(text(root.path("data").path("payment"), "cf_payment_id"))
                .orElse(text(root.path("data").path("payment"), "payment_id"));
    }

    private static String extractPaymentStatus(JsonNode root) {
        return text(root.path("data").path("payment"), "payment_status");
    }

    private static String extractVendorId(JsonNode root) {
        return Optional.ofNullable(text(root.path("data").path("vendor"), "vendor_id"))
                .orElse(text(root.path("data"), "vendor_id"));
    }

    private static String extractVendorStatus(JsonNode root) {
        return Optional.ofNullable(text(root.path("data").path("vendor"), "status"))
                .orElse(text(root.path("data"), "status"));
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
