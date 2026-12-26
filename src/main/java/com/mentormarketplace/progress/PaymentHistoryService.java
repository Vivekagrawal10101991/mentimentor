package com.mentormarketplace.progress;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.payment.model.Refund;
import com.mentormarketplace.payment.model.RefundStatus;
import com.mentormarketplace.payment.repository.RefundRepository;
import com.mentormarketplace.progress.ProgressDtos.PaymentRow;
import com.mentormarketplace.progress.ProgressDtos.PaymentState;
import com.mentormarketplace.user.model.User;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A student's payments and receipts, for classes and packages alike. */
@Service
public class PaymentHistoryService {

    private static final Limit SHOWN = Limit.of(200);
    /** A package nobody paid for is only a changed mind, not a debt. */
    private static final Duration UNPAID_PACKAGE_SHOWN_FOR = Duration.ofDays(7);

    private final PaymentRepository payments;
    private final RefundRepository refunds;

    public PaymentHistoryService(PaymentRepository payments, RefundRepository refunds) {
        this.payments = payments;
        this.refunds = refunds;
    }

    @Transactional(readOnly = true)
    public List<PaymentRow> list(UUID studentId) {
        List<Payment> found = payments.findForStudent(studentId, SHOWN).stream()
                .filter(p -> stateOf(p, Instant.now()) != null)
                .toList();
        Map<UUID, Long> refunded = refunds
                .findByPayment_IdIn(found.stream().map(Payment::getId).toList()).stream()
                .filter(r -> r.getStatus() == RefundStatus.succeeded)
                .collect(Collectors.groupingBy(
                        r -> r.getPayment().getId(), Collectors.summingLong(Refund::getAmount)));
        return found.stream().map(p -> toRow(p, refunded.getOrDefault(p.getId(), 0L))).toList();
    }

    @Transactional(readOnly = true)
    public ProgressDtos.Receipt receipt(UUID studentId, UUID paymentId) {
        Payment payment = payments.findById(paymentId)
                .filter(p -> studentOf(p).getId().equals(studentId))
                .orElseThrow(PaymentHistoryService::notFound);
        PaymentState state = stateOf(payment, Instant.now());
        if (state == null || state == PaymentState.DUE) {
            throw notFound();
        }
        long refunded = refunds.findByPayment_Id(paymentId).stream()
                .filter(r -> r.getStatus() == RefundStatus.succeeded)
                .mapToLong(Refund::getAmount)
                .sum();
        return new ProgressDtos.Receipt(
                payment.getPaymentReference(),
                PersonName.of(studentOf(payment), "Student"),
                payment.getProviderPaymentId() != null
                        ? payment.getProviderPaymentId() : payment.getProviderTransactionId(),
                toRow(payment, refunded));
    }

    @Transactional(readOnly = true)
    public UUID studentOf(UUID paymentId) {
        return payments.findById(paymentId)
                .map(p -> studentOf(p).getId())
                .orElseThrow(PaymentHistoryService::notFound);
    }

    /** Null when there is nothing to show: never paid, and nothing is owed. */
    static PaymentState stateOf(Payment payment, Instant now) {
        PaymentStatus status = payment.getStatus();
        if (status.isTerminalPaid()) {
            return PaymentState.PAID;
        }
        if (status.isRefundedLike()) {
            return status == PaymentStatus.REFUNDED ? PaymentState.REFUNDED : PaymentState.PARTLY_REFUNDED;
        }
        if (payment.getAmount().signum() <= 0) {
            return null;
        }
        PurchasedLearningPackage bought = payment.getLearningPackagePurchase();
        boolean owed = bought == null
                ? payment.getBooking().getStatus() == BookingStatus.completed
                : bought.getStatus() == LearningPackageStatus.PENDING_PAYMENT
                        && payment.getCreatedAt().plus(UNPAID_PACKAGE_SHOWN_FOR).isAfter(now);
        return owed ? PaymentState.DUE : null;
    }

    private static PaymentRow toRow(Payment payment, long refundedPaise) {
        PurchasedLearningPackage bought = payment.getLearningPackagePurchase();
        Booking booking = payment.getBooking();
        return new PaymentRow(
                payment.getId(),
                bought == null ? null : bought.getPurchasedClassCount(),
                booking == null ? null : FeedbackDtos.classTime(booking),
                PersonName.of((bought == null ? booking.getMentor() : bought.getMentor()).getUser(), "Mentor"),
                payment.getAmount(),
                BigDecimal.valueOf(refundedPaise, 2),
                stateOf(payment, Instant.now()),
                payment.getConfirmedAt() != null ? payment.getConfirmedAt() : payment.getCreatedAt());
    }

    private static User studentOf(Payment payment) {
        return payment.getLearningPackagePurchase() != null
                ? payment.getLearningPackagePurchase().getMentee()
                : payment.getBooking().getMentee();
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Payment not found");
    }
}
