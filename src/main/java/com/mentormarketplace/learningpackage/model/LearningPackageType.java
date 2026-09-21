package com.mentormarketplace.learningpackage.model;

import java.math.BigDecimal;

/**
 * Platform-controlled learning package templates.
 * Mentors may only enable/disable these — size and discount are fixed.
 */
public enum LearningPackageType {
    SINGLE("Single Class", "Try a session", 1, 0, 30),
    STARTER("Starter", "Get started", 4, 5, 30),
    PROGRESS("Progress", "Build momentum", 8, 10, 60),
    COMMITMENT("Commitment", "Go deeper", 12, 15, 90);

    private final String displayName;
    private final String learnerLabel;
    private final int classCount;
    private final int discountPercent;
    private final int validityDays;

    LearningPackageType(
            String displayName,
            String learnerLabel,
            int classCount,
            int discountPercent,
            int validityDays
    ) {
        this.displayName = displayName;
        this.learnerLabel = learnerLabel;
        this.classCount = classCount;
        this.discountPercent = discountPercent;
        this.validityDays = validityDays;
    }

    public String displayName() {
        return displayName;
    }

    public String learnerLabel() {
        return learnerLabel;
    }

    public int classCount() {
        return classCount;
    }

    public int discountPercent() {
        return discountPercent;
    }

    public BigDecimal discountPercentDecimal() {
        return BigDecimal.valueOf(discountPercent);
    }

    public int validityDays() {
        return validityDays;
    }
}
