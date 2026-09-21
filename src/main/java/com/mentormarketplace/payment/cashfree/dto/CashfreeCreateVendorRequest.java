package com.mentormarketplace.payment.cashfree.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CashfreeCreateVendorRequest(
        @JsonProperty("vendor_id") String vendorId,
        String status,
        String name,
        String email,
        String phone,
        @JsonProperty("verify_account") Boolean verifyAccount,
        Integer scheduleOption,
        Bank bank,
        Upi upi,
        @JsonProperty("kyc_details") KycDetails kycDetails
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Bank(
            @JsonProperty("account_number") String accountNumber,
            @JsonProperty("account_holder") String accountHolder,
            String ifsc
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Upi(
            String vpa,
            @JsonProperty("account_holder") String accountHolder
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record KycDetails(
            @JsonProperty("account_type") String accountType,
            @JsonProperty("business_type") String businessType,
            String pan,
            String uidai
    ) {
    }
}
