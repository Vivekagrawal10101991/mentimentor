package com.mentormarketplace.learningpackage.service;

import com.mentormarketplace.learningpackage.model.LearningPackageType;
import java.math.BigDecimal;

/**
 * Immutable server-side pricing quote for a learning package.
 * All amounts are whole INR rupees (scale 0, HALF_UP).
 */
public record PackagePricingQuote(
        LearningPackageType packageType,
        BigDecimal baseHourlyRate,
        int classCount,
        BigDecimal discountPercent,
        BigDecimal basePackageValue,
        BigDecimal discountAmount,
        BigDecimal learnerPaidAmount,
        BigDecimal platformCommissionPercent,
        BigDecimal platformCommissionAmount,
        BigDecimal mentorPayoutAmount,
        int validityDays
) {
    public BigDecimal learnerPricePerClass() {
        if (classCount <= 0) {
            return BigDecimal.ZERO;
        }
        return learnerPaidAmount.divide(BigDecimal.valueOf(classCount), 0, java.math.RoundingMode.HALF_UP);
    }

    public BigDecimal mentorPayoutPerClass() {
        if (classCount <= 0) {
            return BigDecimal.ZERO;
        }
        return mentorPayoutAmount.divide(BigDecimal.valueOf(classCount), 0, java.math.RoundingMode.HALF_UP);
    }

    public BigDecimal savingsAmount() {
        return discountAmount;
    }
}
