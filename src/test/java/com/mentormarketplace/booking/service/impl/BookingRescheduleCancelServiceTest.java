package com.mentormarketplace.booking.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.IdempotencyService;
import com.mentormarketplace.booking.dto.contract.CancelBookingRequest;
import com.mentormarketplace.booking.dto.contract.RescheduleBookingRequest;
import com.mentormarketplace.booking.meeting.GoogleMeetManualProvider;
import com.mentormarketplace.booking.meeting.SessionJoinWindowCalculator;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.BookingType;
import com.mentormarketplace.booking.model.MeetingProvider;
import com.mentormarketplace.booking.model.SessionMode;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.booking.service.BookingService;
import com.mentormarketplace.calendar.service.GoogleCalendarSyncPort;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.PaymentProperties;
import com.mentormarketplace.config.SessionProperties;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
import com.mentormarketplace.mentor.availability.schedule.service.BookableSlotPort;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingRescheduleCancelServiceTest {

    @Mock BookingService bookingService;
    @Mock BookingRepository bookingRepository;
    @Mock PaymentRepository paymentRepository;
    @Mock LearningPackageService learningPackageService;
    @Mock SessionReportRepository sessionReportRepository;
    @Mock UserRepository userRepository;
    @Mock BookableSlotPort bookableSlotService;
    @Mock GoogleCalendarSyncPort googleCalendarSyncService;

    BookingContractServiceImpl service;
    UUID bookingId;
    UUID mentorUserId;
    UUID menteeUserId;
    UUID otherUserId;
    Booking booking;

    @BeforeEach
    void setUp() {
        service = new BookingContractServiceImpl(
                bookingService,
                bookingRepository,
                paymentRepository,
                new PaymentProperties(new BigDecimal("15.0"), false),
                new IdempotencyService(null),
                learningPackageService,
                new GoogleMeetManualProvider(),
                new SessionJoinWindowCalculator(new SessionProperties(10, 30, 60)),
                sessionReportRepository,
                userRepository,
                bookableSlotService,
                googleCalendarSyncService,
                org.mockito.Mockito.mock(com.mentormarketplace.notification.service.NotificationPort.class),
                new com.mentormarketplace.notification.support.BookingNotificationVariables(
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
                )
        );

        bookingId = UUID.randomUUID();
        mentorUserId = UUID.randomUUID();
        menteeUserId = UUID.randomUUID();
        otherUserId = UUID.randomUUID();

        User mentee = new User();
        ReflectionTestUtils.setField(mentee, "id", menteeUserId);
        mentee.setFirstName("Ada");

        User mentorUser = new User();
        ReflectionTestUtils.setField(mentorUser, "id", mentorUserId);
        mentorUser.setFirstName("Maya");

        Mentor mentor = new Mentor();
        ReflectionTestUtils.setField(mentor, "id", UUID.randomUUID());
        mentor.setUser(mentorUser);
        mentor.setHourlyRate(new BigDecimal("1000"));

        booking = new Booking();
        ReflectionTestUtils.setField(booking, "id", bookingId);
        booking.setMentee(mentee);
        booking.setMentor(mentor);
        booking.setType(BookingType.SCHEDULED);
        booking.setStatus(BookingStatus.confirmed);
        booking.setSessionMode(SessionMode.VIDEO);
        booking.setScheduledTime(Instant.parse("2030-02-01T10:00:00Z"));
        booking.setMeetingProvider(MeetingProvider.GOOGLE_MEET);
        booking.setMeetingUrl("https://meet.google.com/abc-defg-hij");
        booking.setGoogleCalendarEventId("evt-1");
        ReflectionTestUtils.setField(booking, "createdAt", Instant.now());
        ReflectionTestUtils.setField(booking, "updatedAt", Instant.now());
    }

    @Test
    void rescheduleUpdatesBookingAndCalendar() {
        Instant newStart = Instant.parse("2030-02-02T11:00:00Z");
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(googleCalendarSyncService.updateEventForReschedule(any())).thenAnswer(inv -> inv.getArgument(0));

        var envelope = service.rescheduleBooking(
                bookingId, menteeUserId, new RescheduleBookingRequest(newStart));

        assertEquals(newStart, booking.getScheduledTime());
        assertEquals(newStart, envelope.data().scheduledStartTime());
        verify(bookableSlotService).assertSlotAvailable(booking.getMentor().getId(), newStart, bookingId);
        verify(googleCalendarSyncService).updateEventForReschedule(booking);
    }

    @Test
    void cancelClearsMeetJoinAndUpdatesStatus() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var envelope = service.cancelBooking(
                bookingId, mentorUserId, new CancelBookingRequest("Learner request"));

        assertEquals(BookingStatus.cancelled, booking.getStatus());
        assertEquals("cancelled", envelope.data().status());
        verify(googleCalendarSyncService).cancelCalendarEvent(booking);
    }

    @Test
    void unrelatedUserCannotCancel() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        assertThrows(
                ResourceNotFoundException.class,
                () -> service.cancelBooking(bookingId, otherUserId, new CancelBookingRequest(null))
        );
    }

    @Test
    void learnerCannotJoinOthersBooking() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        assertThrows(
                ResourceNotFoundException.class,
                () -> service.joinSession(bookingId, otherUserId)
        );
    }

    @Test
    void cancelledBookingCannotBeJoined() {
        booking.setStatus(BookingStatus.cancelled);
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        var joined = service.joinSession(bookingId, menteeUserId);
        assertEquals(false, joined.data().canJoin());
        assertEquals("cancelled", joined.data().joinBlockedReason());
        assertNull(joined.data().meetingUrl());
    }

    @Test
    void rescheduleRejectsPastTime() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        assertThrows(
                BadRequestException.class,
                () -> service.rescheduleBooking(
                        bookingId,
                        menteeUserId,
                        new RescheduleBookingRequest(Instant.parse("2020-01-01T00:00:00Z"))
                )
        );
    }
}
