package com.mentormarketplace.payment.payout.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpsertMentorPayoutRequest(
        @NotBlank @Size(min = 3, max = 120) String accountHolderName,
        @Size(min = 9, max = 18) String bankAccountNumber,
        @Pattern(regexp = "^$|^[A-Za-z]{4}0[A-Za-z0-9]{6}$", message = "Invalid IFSC") String bankIfsc,
        @Size(max = 100) String upiVpa,
        @Size(min = 10, max = 10) String pan
) {
}
