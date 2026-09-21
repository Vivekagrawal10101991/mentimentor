package com.mentormarketplace.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Minimal reconciliation view for ops / admin tracing. */
public record PaymentReconciliationData(
        UUID paymentId,
        String paymentReference,
        String status,
        String provider,
        String providerOrderId,
        String providerCfOrderId,
        String providerPaymentId,
        String paymentSessionIdPresent,
        BigDecimal amount,
        BigDecimal platformFeeAmount,
        BigDecimal mentorAmount,
        String currency,
        boolean splitApplied,
        String cashfreeVendorId,
        UUID bookingId,
        UUID purchaseId,
        UUID mentorId,
        UUID learnerId,
        Instant createdAt,
        Instant confirmedAt,
        String failureReason
) {
}
