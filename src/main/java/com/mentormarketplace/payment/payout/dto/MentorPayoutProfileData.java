package com.mentormarketplace.payment.payout.dto;

import java.time.Instant;
import java.util.UUID;

public record MentorPayoutProfileData(
        UUID mentorId,
        String vendorStatus,
        String cashfreeVendorId,
        String accountHolderName,
        String bankAccountMasked,
        String bankIfsc,
        String upiVpaMasked,
        String panLast4,
        boolean settlementReady,
        String failureReason,
        Instant updatedAt
) {
}
