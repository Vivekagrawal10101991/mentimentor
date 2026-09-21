package com.mentormarketplace.learningpackage.model;

public enum LearningPackageStatus {
    /** Order created; awaiting successful payment confirmation. */
    PENDING_PAYMENT,
    /** Paid and redeemable. */
    ACTIVE,
    /** All classes consumed. */
    EXHAUSTED,
    /** Past expiresAt with unused classes. */
    EXPIRED,
    /** Refunded (partial or full); no further redemptions. */
    REFUNDED,
    /** Cancelled before activation or by admin/policy. */
    CANCELLED
}
