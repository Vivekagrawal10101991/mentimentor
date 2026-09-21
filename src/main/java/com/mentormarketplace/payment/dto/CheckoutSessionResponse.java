package com.mentormarketplace.payment.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record CheckoutSessionResponse(
        UUID paymentId,
        String paymentReference,
        String providerOrderId,
        String paymentSessionId,
        BigDecimal amount,
        String currency,
        String status,
        /** sandbox | production — for Cashfree JS SDK mode. */
        String cashfreeMode,
        /** When false, Cashfree keys are absent; SPA may use local verify/mock path. */
        boolean cashfreeEnabled,
        String returnUrl
) {
}
