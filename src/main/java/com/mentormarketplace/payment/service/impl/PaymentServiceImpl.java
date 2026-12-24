package com.mentormarketplace.payment.service.impl;

import com.mentormarketplace.auth.CallerAccess;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.PaymentProperties;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.payment.cashfree.CashfreeProperties;
import com.mentormarketplace.payment.dto.PaymentConfirmRequest;
import com.mentormarketplace.payment.dto.PaymentConfirmResponse;
import com.mentormarketplace.payment.dto.PaymentInitiateRequest;
import com.mentormarketplace.payment.dto.PaymentInitiateResponse;
import com.mentormarketplace.payment.model.PaymentTransaction;
import com.mentormarketplace.payment.model.PaymentTransactionType;
import com.mentormarketplace.payment.repository.PaymentTransactionRepository;
import com.mentormarketplace.payment.service.PaymentFulfillmentService;
import com.mentormarketplace.payment.service.PaymentService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PaymentProperties paymentProperties;
    private final PaymentFulfillmentService paymentFulfillmentService;
    private final CashfreeProperties cashfreeProperties;

    public PaymentServiceImpl(
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            PaymentProperties paymentProperties,
            PaymentFulfillmentService paymentFulfillmentService,
            CashfreeProperties cashfreeProperties
    ) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.paymentProperties = paymentProperties;
        this.paymentFulfillmentService = paymentFulfillmentService;
        this.cashfreeProperties = cashfreeProperties;
    }

    @Override
    @Transactional
    public PaymentInitiateResponse initiatePayment(PaymentInitiateRequest request, UUID callerUserId) {
        Booking booking = bookingRepository.findById(request.bookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + request.bookingId()));
        CallerAccess.requireOwner(booking.getMentee().getId(), callerUserId);

        if (booking.isPackageRedemption()) {
            throw new BadRequestException("Package-redeemed sessions do not require a separate payment");
        }
        if (booking.getTotalAmount() == null || booking.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Booking has no payable amount; end session before initiating payment");
        }
        if (booking.getStatus() != BookingStatus.completed) {
            throw new BadRequestException("Booking must be COMPLETED before initiating payment");
        }

        Payment payment = paymentRepository.findTopByBooking_IdOrderByCreatedAtDesc(booking.getId())
                .orElseGet(() -> createPaymentForBooking(booking));

        if (payment.getStatus().isTerminalPaid()) {
            throw new BadRequestException("Payment is already successful for this booking");
        }

        if (payment.getStatus() != PaymentStatus.INITIATED
                && payment.getStatus() != PaymentStatus.ORDER_CREATED
                && payment.getStatus() != PaymentStatus.PENDING) {
            payment.setStatus(PaymentStatus.INITIATED);
            payment = paymentRepository.save(payment);
        }

        recordTransaction(payment, PaymentTransactionType.INITIATE, null);

        return new PaymentInitiateResponse(
                payment.getId(),
                booking.getId(),
                payment.getPaymentReference(),
                payment.getAmount(),
                payment.getPlatformFeePercent(),
                payment.getPlatformFeeAmount(),
                payment.getMentorAmount(),
                payment.getStatus()
        );
    }

    @Override
    @Transactional
    public PaymentConfirmResponse confirmPayment(PaymentConfirmRequest request, UUID callerUserId) {
        // When Cashfree is live, client-side confirm is disabled — use verify/webhook.
        if (cashfreeProperties.isConfigured()) {
            throw new BadRequestException(
                    "Direct payment confirm is disabled while Cashfree is configured. "
                            + "Complete checkout and call /payments/{id}/verify, or wait for the webhook."
            );
        }
        // Without Cashfree nothing proves money moved, so this must be switched on deliberately.
        if (!paymentProperties.mockConfirmEnabled()) {
            throw new BadRequestException("Online payment is currently unavailable. Please try again later.");
        }

        Payment payment = paymentRepository.findById(request.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + request.paymentId()));
        CallerAccess.requireOwner(resolvePayerId(payment), callerUserId);

        if (payment.getStatus().isTerminalPaid()) {
            return alreadyConfirmedResponse(payment);
        }

        if (payment.getStatus() != PaymentStatus.INITIATED
                && payment.getStatus() != PaymentStatus.ORDER_CREATED
                && payment.getStatus() != PaymentStatus.PENDING) {
            throw new BadRequestException("Payment is not in a confirmable state");
        }

        Payment saved = paymentFulfillmentService.markPaid(
                payment.getId(),
                request.providerTransactionId(),
                "MOCK_SUCCESS",
                request.providerTransactionId()
        );
        Mentor mentor = resolveMentor(saved);
        return new PaymentConfirmResponse(
                saved.getId(),
                saved.getPaymentReference(),
                saved.getProviderTransactionId(),
                saved.getStatus(),
                mentor.getWalletBalance(),
                saved.getConfirmedAt()
        );
    }

    private PaymentConfirmResponse alreadyConfirmedResponse(Payment payment) {
        Mentor mentor = resolveMentor(payment);
        return new PaymentConfirmResponse(
                payment.getId(),
                payment.getPaymentReference(),
                payment.getProviderTransactionId(),
                payment.getStatus(),
                mentor.getWalletBalance(),
                payment.getConfirmedAt()
        );
    }

    private static UUID resolvePayerId(Payment payment) {
        if (payment.getBooking() != null) {
            return payment.getBooking().getMentee().getId();
        }
        PurchasedLearningPackage purchase = payment.getLearningPackagePurchase();
        return purchase != null ? purchase.getMentee().getId() : null;
    }

    private Mentor resolveMentor(Payment payment) {
        if (payment.getBooking() != null) {
            return payment.getBooking().getMentor();
        }
        PurchasedLearningPackage purchase = payment.getLearningPackagePurchase();
        if (purchase != null) {
            return purchase.getMentor();
        }
        throw new BadRequestException("Payment is not linked to a booking or package purchase");
    }

    private Payment createPaymentForBooking(Booking booking) {
        // Single-session: base value = amount paid; commission on base (15% default).
        BigDecimal amount = booking.getTotalAmount().setScale(0, RoundingMode.HALF_UP);
        BigDecimal feePercent = paymentProperties.platformFeePercent().setScale(2, RoundingMode.HALF_UP);
        BigDecimal platformFeeAmount = amount
                .multiply(feePercent)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        BigDecimal mentorAmount = amount.subtract(platformFeeAmount).setScale(0, RoundingMode.HALF_UP);

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(amount);
        payment.setCurrency("INR");
        payment.setPlatformFeePercent(feePercent);
        payment.setPlatformFeeAmount(platformFeeAmount);
        payment.setMentorAmount(mentorAmount);
        payment.setStatus(PaymentStatus.INITIATED);
        payment.setProvider("cashfree");
        payment.setPaymentReference("pay_" + booking.getId().toString().replace("-", ""));
        return paymentRepository.save(payment);
    }

    private void recordTransaction(Payment payment, PaymentTransactionType type, String providerTransactionId) {
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setPayment(payment);
        transaction.setType(type);
        transaction.setAmount(payment.getAmount());
        transaction.setProviderTransactionId(providerTransactionId);
        paymentTransactionRepository.save(transaction);
    }
}
