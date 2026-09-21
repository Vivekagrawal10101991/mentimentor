package com.mentormarketplace.payment.service;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.calendar.service.GoogleCalendarSyncPort;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.payment.model.PaymentTransaction;
import com.mentormarketplace.payment.model.PaymentTransactionType;
import com.mentormarketplace.payment.repository.PaymentTransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent fulfillment after Cashfree (or verified) payment success.
 * Safe under duplicate webhooks and concurrent verify calls.
 */
@Service
public class PaymentFulfillmentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentFulfillmentService.class);

    private final PaymentRepository paymentRepository;
    private final MentorRepository mentorRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final LearningPackageService learningPackageService;
    private final BookingRepository bookingRepository;
    private final GoogleCalendarSyncPort googleCalendarSyncService;

    public PaymentFulfillmentService(
            PaymentRepository paymentRepository,
            MentorRepository mentorRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            @Lazy LearningPackageService learningPackageService,
            BookingRepository bookingRepository,
            @Lazy GoogleCalendarSyncPort googleCalendarSyncService
    ) {
        this.paymentRepository = paymentRepository;
        this.mentorRepository = mentorRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.learningPackageService = learningPackageService;
        this.bookingRepository = bookingRepository;
        this.googleCalendarSyncService = googleCalendarSyncService;
    }

    @Transactional
    public Payment markPaid(
            UUID paymentId,
            String providerPaymentId,
            String providerPaymentStatus,
            String providerTransactionId
    ) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));

        if (payment.getStatus().isTerminalPaid()) {
            return payment;
        }
        if (payment.getStatus().isRefundedLike()) {
            log.info("Ignoring paid event for already-refunded payment {}", paymentId);
            return payment;
        }

        boolean creditWallet = !payment.isSplitApplied();
        Mentor mentor = resolveMentor(payment);
        if (creditWallet) {
            BigDecimal walletBalance = mentor.getWalletBalance() == null ? BigDecimal.ZERO : mentor.getWalletBalance();
            mentor.setWalletBalance(walletBalance.add(payment.getMentorAmount()).setScale(2, RoundingMode.HALF_UP));
            mentorRepository.save(mentor);
        }

        payment.setStatus(PaymentStatus.PAID);
        payment.setConfirmedAt(Instant.now());
        payment.setProviderPaymentId(providerPaymentId);
        payment.setProviderPaymentStatus(providerPaymentStatus);
        if (providerTransactionId != null && !providerTransactionId.isBlank()) {
            payment.setProviderTransactionId(providerTransactionId);
        } else if (providerPaymentId != null) {
            payment.setProviderTransactionId(providerPaymentId);
        }
        payment.setFailureReason(null);
        Payment saved = paymentRepository.save(payment);

        if (saved.isPackagePurchasePayment()) {
            learningPackageService.activatePurchaseAfterPayment(saved.getLearningPackagePurchase());
        }

        Booking booking = saved.getBooking();
        if (booking != null
                && (booking.getStatus() == BookingStatus.payment_pending
                || booking.getStatus() == BookingStatus.created)) {
            booking.setStatus(BookingStatus.confirmed);
            bookingRepository.save(booking);
            try {
                googleCalendarSyncService.syncBooking(booking.getId());
            } catch (Exception e) {
                log.warn(
                        "Calendar sync after payment failed bookingId={} cause={}",
                        booking.getId(),
                        e.getClass().getSimpleName()
                );
            }
        }

        PaymentTransaction txn = new PaymentTransaction();
        txn.setPayment(saved);
        txn.setType(PaymentTransactionType.CONFIRM);
        txn.setAmount(saved.getAmount());
        txn.setProviderTransactionId(saved.getProviderTransactionId());
        paymentTransactionRepository.save(txn);

        log.info(
                "Payment {} marked PAID orderId={} splitApplied={} package={}",
                saved.getId(),
                saved.getProviderOrderId(),
                saved.isSplitApplied(),
                saved.isPackagePurchasePayment()
        );
        return saved;
    }

    @Transactional
    public Payment markFailed(UUID paymentId, String reason, String providerPaymentStatus) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));
        if (payment.getStatus().isTerminalPaid() || payment.getStatus().isRefundedLike()) {
            return payment;
        }
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(reason);
        payment.setProviderPaymentStatus(providerPaymentStatus);
        return paymentRepository.save(payment);
    }

    @Transactional
    public Payment markCancelled(UUID paymentId, String reason) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));
        if (payment.getStatus().isTerminalPaid() || payment.getStatus().isRefundedLike()) {
            return payment;
        }
        payment.setStatus(PaymentStatus.CANCELLED);
        payment.setFailureReason(reason);
        return paymentRepository.save(payment);
    }

    private Mentor resolveMentor(Payment payment) {
        if (payment.getBooking() != null) {
            return payment.getBooking().getMentor();
        }
        if (payment.getLearningPackagePurchase() != null) {
            return payment.getLearningPackagePurchase().getMentor();
        }
        throw new IllegalStateException("Payment is not linked to a booking or package purchase");
    }
}
