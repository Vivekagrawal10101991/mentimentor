package com.mentormarketplace.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.payment.repository.PaymentTransactionRepository;
import com.mentormarketplace.payment.service.PaymentFulfillmentService;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentFulfillmentServiceTest {

    @Mock PaymentRepository paymentRepository;
    @Mock MentorRepository mentorRepository;
    @Mock PaymentTransactionRepository paymentTransactionRepository;
    @Mock LearningPackageService learningPackageService;
    @Mock com.mentormarketplace.booking.repository.BookingRepository bookingRepository;
    @Mock com.mentormarketplace.calendar.service.GoogleCalendarSyncPort googleCalendarSyncService;
    @Mock com.mentormarketplace.notification.service.NotificationPort notificationService;

    PaymentFulfillmentService service;

    @BeforeEach
    void setUp() {
        var bookingVars = new com.mentormarketplace.notification.support.BookingNotificationVariables(
                new com.mentormarketplace.config.NotificationProperties(
                        "https://mentimentor.com",
                        "MentiMentor",
                        "support@mentimentor.com",
                        "",
                        "",
                        "",
                        "",
                        false,
                        3
                )
        );
        service = new PaymentFulfillmentService(
                paymentRepository,
                mentorRepository,
                paymentTransactionRepository,
                learningPackageService,
                bookingRepository,
                googleCalendarSyncService,
                notificationService,
                bookingVars
        );
    }

    @Test
    void duplicatePaidIsIdempotent() {
        UUID id = UUID.randomUUID();
        Payment payment = new Payment();
        payment.setStatus(PaymentStatus.PAID);
        payment.setAmount(new BigDecimal("1000"));
        when(paymentRepository.findById(id)).thenReturn(Optional.of(payment));

        Payment result = service.markPaid(id, "cf_pay", "SUCCESS", "cf_pay");
        assertEquals(PaymentStatus.PAID, result.getStatus());
        verify(learningPackageService, never()).activatePurchaseAfterPayment(any());
        verify(mentorRepository, never()).save(any());
    }

    @Test
    void marksPaidAndActivatesPackage() {
        UUID id = UUID.randomUUID();
        Mentor mentor = new Mentor();
        mentor.setWalletBalance(BigDecimal.ZERO);

        PurchasedLearningPackage purchase = new PurchasedLearningPackage();
        purchase.setStatus(LearningPackageStatus.PENDING_PAYMENT);
        purchase.setMentor(mentor);

        Payment payment = new Payment();
        // Payment.id is generated; we look up by repository mock
        payment.setStatus(PaymentStatus.ORDER_CREATED);
        payment.setAmount(new BigDecimal("10200"));
        payment.setMentorAmount(new BigDecimal("8400"));
        payment.setPlatformFeeAmount(new BigDecimal("1800"));
        payment.setPlatformFeePercent(new BigDecimal("15"));
        payment.setLearningPackagePurchase(purchase);
        payment.setSplitApplied(true);
        payment.setPaymentReference("pkgpay_test");

        when(paymentRepository.findById(id)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Payment result = service.markPaid(id, "cf_pay_1", "SUCCESS", "cf_pay_1");
        assertEquals(PaymentStatus.PAID, result.getStatus());
        verify(learningPackageService).activatePurchaseAfterPayment(purchase);
        // Split applied → no wallet credit
        verify(mentorRepository, never()).save(any());
    }
}
