package com.mentormarketplace.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.progress.ProgressDtos.PaymentState;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProgressRulesTest {

    private static final Instant NOW = Instant.now();
    private static final FeedbackDtos.RateRequest RATING =
            new FeedbackDtos.RateRequest(new FeedbackDtos.Ratings(5, 4, 3, 2, 1), " Good ");

    private final UUID mentor = UUID.randomUUID();
    private final UUID classId = UUID.randomUUID();
    private final Booking booking = mock(Booking.class, RETURNS_DEEP_STUBS);
    private final BookingRepository bookings = mock(BookingRepository.class);
    private final ClassFeedbackRepository feedback = mock(ClassFeedbackRepository.class);
    private final FeedbackService service = new FeedbackService(feedback, bookings);

    @Test
    void averagesEachPointAndOverall() {
        var average = ProgressService.averages(List.of(
                new FeedbackDtos.Ratings(5, 4, 3, 2, 1), new FeedbackDtos.Ratings(4, 4, 4, 4, 4)));
        assertEquals(4.5, average.attention());
        assertEquals(2.5, average.punctuality());
        assertEquals(3.5, average.overall(), 1e-9);
    }

    @Test
    void onlyTheMentorOfAFinishedClassCanRate() {
        when(bookings.findById(classId)).thenReturn(Optional.of(booking));
        when(booking.getMentor().getUser().getId()).thenReturn(mentor);
        when(booking.getStatus()).thenReturn(BookingStatus.confirmed);
        when(feedback.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        assertThrows(ResourceNotFoundException.class, () -> service.rate(UUID.randomUUID(), classId, RATING));
        assertThrows(BadRequestException.class, () -> service.rate(mentor, classId, RATING));
        verify(feedback, never()).saveAndFlush(any());

        when(booking.getStatus()).thenReturn(BookingStatus.completed);
        assertEquals("Good", service.rate(mentor, classId, RATING).comment());
    }

    @Test
    void oldFeedbackCannotBeChanged() {
        when(bookings.findById(classId)).thenReturn(Optional.of(booking));
        when(booking.getMentor().getUser().getId()).thenReturn(mentor);
        when(booking.getStatus()).thenReturn(BookingStatus.completed);
        ClassFeedback old = mock(ClassFeedback.class);
        when(old.getCreatedAt()).thenReturn(NOW.minus(Duration.ofDays(8)));
        when(feedback.findByBooking_Id(classId)).thenReturn(Optional.of(old));
        assertThrows(BadRequestException.class, () -> service.rate(mentor, classId, RATING));
    }

    @Test
    void showsOnlyMoneyPaidOrOwed() {
        assertEquals(PaymentState.PAID, state(PaymentStatus.SUCCESS, BookingStatus.completed));
        assertEquals(PaymentState.REFUNDED, state(PaymentStatus.REFUNDED, BookingStatus.cancelled));
        assertEquals(PaymentState.DUE, state(PaymentStatus.FAILED, BookingStatus.completed));
        assertNull(state(PaymentStatus.INITIATED, BookingStatus.cancelled));
        assertEquals(PaymentState.DUE, packageState(LearningPackageStatus.PENDING_PAYMENT, 1));
        assertNull(packageState(LearningPackageStatus.PENDING_PAYMENT, 8));
        assertNull(packageState(LearningPackageStatus.CANCELLED, 1));
    }

    private static PaymentState state(PaymentStatus status, BookingStatus bookingStatus) {
        Payment payment = payment(status);
        Booking booking = mock(Booking.class);
        when(booking.getStatus()).thenReturn(bookingStatus);
        when(payment.getBooking()).thenReturn(booking);
        return PaymentHistoryService.stateOf(payment, NOW);
    }

    private static PaymentState packageState(LearningPackageStatus status, int daysOld) {
        Payment payment = payment(PaymentStatus.INITIATED);
        PurchasedLearningPackage bought = mock(PurchasedLearningPackage.class);
        when(bought.getStatus()).thenReturn(status);
        when(payment.getLearningPackagePurchase()).thenReturn(bought);
        when(payment.getCreatedAt()).thenReturn(NOW.minus(Duration.ofDays(daysOld)));
        return PaymentHistoryService.stateOf(payment, NOW);
    }

    private static Payment payment(PaymentStatus status) {
        Payment payment = mock(Payment.class);
        when(payment.getStatus()).thenReturn(status);
        when(payment.getAmount()).thenReturn(BigDecimal.TEN);
        return payment;
    }
}
