package com.mentormarketplace.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentVerifyResponse(
        UUID paymentId,
        String paymentReference,
        String status,
        BigDecimal amount,
        String currency,
        Instant confirmedAt,
        UUID purchaseId,
        Integer remainingClassCount,
        String message
) {
}
