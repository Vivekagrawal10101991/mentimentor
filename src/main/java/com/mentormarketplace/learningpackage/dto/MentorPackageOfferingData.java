package com.mentormarketplace.learningpackage.dto;

import java.math.BigDecimal;

public record MentorPackageOfferingData(
        String packageType,
        String displayName,
        int classCount,
        int discountPercent,
        boolean enabled,
        BigDecimal baseHourlyRate,
        BigDecimal basePackageValue,
        BigDecimal learnerPaidAmount,
        BigDecimal learnerPricePerClass,
        BigDecimal platformCommissionAmount,
        BigDecimal mentorPayoutAmount,
        BigDecimal mentorPayoutPerClass,
        BigDecimal savingsAmount,
        int validityDays
) {
}
