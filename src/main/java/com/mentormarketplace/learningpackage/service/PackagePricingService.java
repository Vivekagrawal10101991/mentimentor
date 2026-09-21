package com.mentormarketplace.learningpackage.service;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.learningpackage.config.LearningPackageProperties;
import com.mentormarketplace.learningpackage.model.LearningPackageType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

/**
 * Central pricing engine for learning packages.
 * Commission is always calculated from the original base package value, not the discounted learner price.
 */
@Service
public class PackagePricingService {

    private static final RoundingMode MONEY_ROUNDING = RoundingMode.HALF_UP;
    private static final int INR_SCALE = 0;

    private final LearningPackageProperties properties;

    public PackagePricingService(LearningPackageProperties properties) {
        this.properties = properties;
    }

    public PackagePricingQuote quote(BigDecimal baseHourlyRate, LearningPackageType type) {
        if (baseHourlyRate == null || baseHourlyRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Mentor base hourly rate is not available");
        }
        if (type == null) {
            throw new BadRequestException("Package type is required");
        }

        BigDecimal rate = roundInr(baseHourlyRate);
        BigDecimal classCount = BigDecimal.valueOf(type.classCount());
        BigDecimal basePackageValue = roundInr(rate.multiply(classCount));
        BigDecimal discountPercent = type.discountPercentDecimal();
        BigDecimal discountAmount = roundInr(
                basePackageValue.multiply(discountPercent).divide(BigDecimal.valueOf(100), 4, MONEY_ROUNDING)
        );
        BigDecimal learnerPaidAmount = roundInr(basePackageValue.subtract(discountAmount));

        BigDecimal commissionPercent = properties.platformCommissionPercent().setScale(2, MONEY_ROUNDING);
        BigDecimal platformCommissionAmount = roundInr(
                basePackageValue.multiply(commissionPercent).divide(BigDecimal.valueOf(100), 4, MONEY_ROUNDING)
        );
        BigDecimal mentorPayoutAmount = roundInr(learnerPaidAmount.subtract(platformCommissionAmount));
        if (mentorPayoutAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Package economics would produce a negative mentor payout");
        }

        return new PackagePricingQuote(
                type,
                rate,
                type.classCount(),
                discountPercent,
                basePackageValue,
                discountAmount,
                learnerPaidAmount,
                commissionPercent,
                platformCommissionAmount,
                mentorPayoutAmount,
                type.validityDays()
        );
    }

    /** Whole-rupee rounding used for display, payment orders, and persisted snapshots. */
    public static BigDecimal roundInr(BigDecimal amount) {
        if (amount == null) {
            return BigDecimal.ZERO;
        }
        return amount.setScale(INR_SCALE, MONEY_ROUNDING);
    }
}
