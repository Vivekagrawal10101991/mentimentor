package com.mentormarketplace.tutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.repository.PurchasedLearningPackageRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TutorAccessServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-31T10:00:00Z");

    private final UUID userId = UUID.randomUUID();
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PurchasedLearningPackageRepository packages = mock(PurchasedLearningPackageRepository.class);
    private final TutorAccessService service =
            new TutorAccessService(payments, packages, new TutorProperties("key", "model", 20, 30));

    @BeforeEach
    void nothingPaid() {
        when(payments.findLatestClassPaymentTime(any(), any(), any())).thenReturn(Optional.empty());
        when(packages.findLatestExpiry(any(), any())).thenReturn(Optional.empty());
    }

    @Test
    void lockedWithoutAPayment() {
        assertEquals(Optional.empty(), service.accessUntil(userId, NOW));
    }

    @Test
    void singleClassOpensForThirtyDays() {
        Instant paidAt = NOW.minus(Duration.ofDays(29));
        when(payments.findLatestClassPaymentTime(any(), any(), any())).thenReturn(Optional.of(paidAt));
        assertEquals(Optional.of(paidAt.plus(Duration.ofDays(30))), service.accessUntil(userId, NOW));
        assertEquals(Optional.empty(), service.accessUntil(userId, NOW.plus(Duration.ofDays(1))));
    }

    @Test
    void laterOfPackageAndClassWins() {
        Instant expiry = NOW.plus(Duration.ofDays(80));
        when(packages.findLatestExpiry(any(), any())).thenReturn(Optional.of(expiry));
        when(payments.findLatestClassPaymentTime(any(), any(), any())).thenReturn(Optional.of(NOW));
        assertEquals(Optional.of(expiry), service.accessUntil(userId, NOW));
    }

    @Test
    void refundedAndUnpaidNeverCount() {
        service.accessUntil(userId, NOW);
        verify(payments).findLatestClassPaymentTime(eq(userId),
                argThat(s -> s.contains(PaymentStatus.PAID) && !s.contains(PaymentStatus.REFUNDED)
                        && !s.contains(PaymentStatus.PENDING)), any());
        verify(packages).findLatestExpiry(eq(userId),
                argThat(s -> s.contains(LearningPackageStatus.ACTIVE) && !s.contains(LearningPackageStatus.REFUNDED)
                        && !s.contains(LearningPackageStatus.PENDING_PAYMENT)));
    }
}
