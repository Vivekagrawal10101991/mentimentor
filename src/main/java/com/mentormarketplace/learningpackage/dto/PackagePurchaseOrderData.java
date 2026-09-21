package com.mentormarketplace.learningpackage.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PackagePurchaseOrderData(
        UUID purchaseId,
        UUID paymentId,
        String paymentReference,
        UUID mentorId,
        String packageType,
        String displayName,
        int classCount,
        BigDecimal learnerPaidAmount,
        BigDecimal savingsAmount,
        int validityDays,
        String status,
        Instant expiresAtPreview,
        String currency
) {
}
