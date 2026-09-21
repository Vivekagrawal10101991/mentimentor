package com.mentormarketplace.payment.cashfree.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CashfreeCreateRefundRequest(
        @JsonProperty("refund_id") String refundId,
        @JsonProperty("refund_amount") BigDecimal refundAmount,
        @JsonProperty("refund_note") String refundNote,
        @JsonProperty("refund_speed") String refundSpeed
) {
}
