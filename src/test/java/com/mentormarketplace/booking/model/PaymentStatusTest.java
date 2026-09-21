package com.mentormarketplace.booking.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaymentStatusTest {

    @Test
    void paidAliasesAreTerminalPaid() {
        assertTrue(PaymentStatus.PAID.isTerminalPaid());
        assertTrue(PaymentStatus.SUCCESS.isTerminalPaid());
        assertTrue(PaymentStatus.COMPLETED.isTerminalPaid());
        assertFalse(PaymentStatus.PENDING.isTerminalPaid());
        assertFalse(PaymentStatus.FAILED.isTerminalPaid());
    }

    @Test
    void checkoutAllowedStates() {
        assertTrue(PaymentStatus.INITIATED.canStartCheckout());
        assertTrue(PaymentStatus.ORDER_CREATED.canStartCheckout());
        assertTrue(PaymentStatus.FAILED.canStartCheckout());
        assertFalse(PaymentStatus.PAID.canStartCheckout());
        assertFalse(PaymentStatus.REFUNDED.canStartCheckout());
    }
}
