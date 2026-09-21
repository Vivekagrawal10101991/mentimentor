package com.mentormarketplace.payment.cashfree.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CashfreeOrderResponse(
        @JsonProperty("cf_order_id") String cfOrderId,
        @JsonProperty("order_id") String orderId,
        @JsonProperty("order_amount") BigDecimal orderAmount,
        @JsonProperty("order_currency") String orderCurrency,
        @JsonProperty("order_status") String orderStatus,
        @JsonProperty("payment_session_id") String paymentSessionId
) {
}
