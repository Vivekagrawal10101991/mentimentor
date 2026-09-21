package com.mentormarketplace.learningpackage.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PurchasedLearningPackageData(
        UUID id,
        UUID mentorId,
        String mentorName,
        UUID menteeId,
        String menteeName,
        String packageType,
        String displayName,
        int purchasedClassCount,
        int remainingClassCount,
        int completedClassCount,
        String status,
        Instant purchasedAt,
        Instant expiresAt,
        BigDecimal learnerPaidAmount,
        BigDecimal savingsAmount,
        /** Mentor-only fields; null for mentee responses. */
        BigDecimal mentorPayoutAmount,
        BigDecimal baseHourlyRateSnapshot
) {
}
