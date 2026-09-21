package com.mentormarketplace.payment.cashfree.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CashfreeCreateOrderRequest(
        @JsonProperty("order_id") String orderId,
        @JsonProperty("order_amount") BigDecimal orderAmount,
        @JsonProperty("order_currency") String orderCurrency,
        @JsonProperty("order_note") String orderNote,
        @JsonProperty("customer_details") CustomerDetails customerDetails,
        @JsonProperty("order_meta") OrderMeta orderMeta,
        @JsonProperty("order_splits") List<VendorSplit> orderSplits
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CustomerDetails(
            @JsonProperty("customer_id") String customerId,
            @JsonProperty("customer_phone") String customerPhone,
            @JsonProperty("customer_email") String customerEmail,
            @JsonProperty("customer_name") String customerName
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderMeta(
            @JsonProperty("return_url") String returnUrl,
            @JsonProperty("notify_url") String notifyUrl
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record VendorSplit(
            @JsonProperty("vendor_id") String vendorId,
            BigDecimal amount,
            BigDecimal percentage,
            Map<String, String> tags
    ) {
        public static VendorSplit amountSplit(String vendorId, BigDecimal amount) {
            return new VendorSplit(vendorId, amount, null, null);
        }
    }
}
