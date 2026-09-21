package com.mentormarketplace.payment.cashfree.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CashfreeVendorResponse(
        @JsonProperty("vendor_id") String vendorId,
        String status,
        String name,
        String email,
        String phone,
        String message
) {
}
