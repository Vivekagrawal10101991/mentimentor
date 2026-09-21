package com.mentormarketplace.booking.model;

/**
 * Local payment lifecycle. Cashfree is the source of truth for terminal paid/failed states;
 * frontend checkout success alone never marks a payment PAID.
 */
public enum PaymentStatus {
    /** Local payment row created; Cashfree order not yet created. */
    INITIATED,
    /** Cashfree order created; checkout session available. */
    ORDER_CREATED,
    /** Learner is in checkout / payment in flight. */
    PENDING,
    /** Verified successful capture (preferred terminal success). */
    PAID,
    /** Legacy alias treated as paid (pre-Cashfree rows). */
    SUCCESS,
    /** Legacy alias treated as paid. */
    COMPLETED,
    FAILED,
    CANCELLED,
    REFUNDED,
    PARTIALLY_REFUNDED;

    public boolean isTerminalPaid() {
        return this == PAID || this == SUCCESS || this == COMPLETED;
    }

    public boolean isRefundedLike() {
        return this == REFUNDED || this == PARTIALLY_REFUNDED;
    }

    public boolean canStartCheckout() {
        return this == INITIATED || this == ORDER_CREATED || this == PENDING || this == FAILED;
    }
}
