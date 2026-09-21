package com.mentormarketplace.learningpackage.dto;

import java.math.BigDecimal;

/** Public mentee-facing package quote — no commission or mentor payout. */
public record PublicLearningPackageData(
        String packageType,
        String displayName,
        String learnerLabel,
        int classCount,
        int discountPercent,
        BigDecimal learnerPaidAmount,
        BigDecimal learnerPricePerClass,
        BigDecimal savingsAmount,
        int validityDays,
        String currency
) {
}
