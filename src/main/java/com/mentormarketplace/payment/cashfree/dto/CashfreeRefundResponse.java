package com.mentormarketplace.payment.cashfree.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CashfreeRefundResponse(
        @JsonProperty("cf_refund_id") String cfRefundId,
        @JsonProperty("refund_id") String refundId,
        @JsonProperty("order_id") String orderId,
        @JsonProperty("refund_amount") BigDecimal refundAmount,
        @JsonProperty("refund_status") String refundStatus,
        @JsonProperty("status_description") String statusDescription
) {
}
