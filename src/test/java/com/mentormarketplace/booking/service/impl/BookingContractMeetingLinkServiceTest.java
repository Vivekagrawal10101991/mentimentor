package com.mentormarketplace.booking.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.IdempotencyService;
import com.mentormarketplace.booking.dto.contract.CompleteSessionRequest;
import com.mentormarketplace.booking.dto.contract.JoinSessionEnvelope;
import com.mentormarketplace.booking.dto.contract.MeetingLinkRequest;
import com.mentormarketplace.booking.dto.contract.SessionReportRequest;
import com.mentormarketplace.booking.meeting.GoogleMeetManualProvider;
import com.mentormarketplace.booking.meeting.SessionJoinWindowCalculator;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.BookingType;
import com.mentormarketplace.booking.model.MeetingProvider;
import com.mentormarketplace.booking.model.SessionMode;
import com.mentormarketplace.booking.model.SessionReport;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.booking.service.BookingService;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.PaymentProperties;
import com.mentormarketplace.config.SessionProperties;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingContractMeetingLinkServiceTest {

    @Mock private BookingService bookingService;
    @Mock private BookingRepository bookingRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private LearningPackageService learningPackageService;
    @Mock private SessionReportRepository sessionReportRepository;
    @Mock private UserRepository userRepository;
    @Mock private com.mentormarketplace.mentor.availability.schedule.service.BookableSlotPort bookableSlotService;
    @Mock private com.mentormarketplace.calendar.service.GoogleCalendarSyncPort googleCalendarSyncService;

    private BookingContractServiceImpl service;

    private UUID bookingId;
    private UUID mentorUserId;
    private UUID menteeUserId;
    private UUID otherUserId;
    private Booking booking;

    @BeforeEach
    void setUp() {
        // Concrete Redis-backed service is hard to mock on newer JDKs; unused in these tests.
        IdempotencyService idempotencyService = new IdempotencyService(null);

        service = new BookingContractServiceImpl(
                bookingService,
                bookingRepository,
                paymentRepository,
                new PaymentProperties(new BigDecimal("15.0"), false),
                idempotencyService,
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
        mentee.setLastName("Learner");

        User mentorUser = new User();
        ReflectionTestUtils.setField(mentorUser, "id", mentorUserId);
        mentorUser.setFirstName("Maya");
        mentorUser.setLastName("Mentor");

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
        booking.setScheduledTime(Instant.now().plusSeconds(300));
        ReflectionTestUtils.setField(booking, "createdAt", Instant.now());
        ReflectionTestUtils.setField(booking, "updatedAt", Instant.now());
    }

    @Test
    void mentorCanAddMeetingLinkToOwnSession() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        var envelope = service.setMeetingLink(
                bookingId,
                mentorUserId,
                new MeetingLinkRequest("https://meet.google.com/abc-defg-hij")
        );

        assertEquals(MeetingProvider.GOOGLE_MEET.name(), envelope.data().meetingProvider());
        assertNull(envelope.data().meetingUrl());
        assertTrue(envelope.data().hasMeetingLink());
        assertFalse(envelope.data().canManageMeetingLink());
    }

    @Test
    void otherMentorCannotModifyMeetingLink() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.setMeetingLink(
                        bookingId,
                        otherUserId,
                        new MeetingLinkRequest("https://meet.google.com/abc-defg-hij")
                )
        );
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void menteeCannotSetMeetingLink() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.setMeetingLink(
                        bookingId,
                        menteeUserId,
                        new MeetingLinkRequest("https://meet.google.com/abc-defg-hij")
                )
        );
    }

    @Test
    void invalidMeetingUrlRejected() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        assertThrows(
                BadRequestException.class,
                () -> service.setMeetingLink(
                        bookingId,
                        mentorUserId,
                        new MeetingLinkRequest("https://zoom.us/j/123")
                )
        );
    }

    @Test
    void menteeCanSeeMeetingReadyWithoutRawUrl() {
        booking.setMeetingProvider(MeetingProvider.GOOGLE_MEET);
        booking.setMeetingUrl("https://meet.google.com/abc-defg-hij");
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        var envelope = service.getBooking(bookingId, menteeUserId);

        assertNull(envelope.data().meetingUrl());
        assertTrue(envelope.data().hasMeetingLink());
        assertEquals("mentee", envelope.data().viewerRole());
        assertFalse(envelope.data().canManageMeetingLink());
    }

    @Test
    void unrelatedUserCannotViewSession() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.getBooking(bookingId, otherUserId)
        );
    }

    @Test
    void joinRecordsTimestampAndReturnsUrlInsideWindow() {
        booking.setMeetingProvider(MeetingProvider.GOOGLE_MEET);
        booking.setMeetingUrl("https://meet.google.com/abc-defg-hij");
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        JoinSessionEnvelope joined = service.joinSession(bookingId, menteeUserId);

        assertTrue(joined.data().canJoin());
        assertEquals("https://meet.google.com/abc-defg-hij", joined.data().meetingUrl());
        assertEquals(BookingStatus.started.name(), joined.data().status());
        assertNotNull(joined.data().joinedAt());
        assertNotNull(booking.getMenteeJoinedAt());
    }

    @Test
    void joinDoesNotCompleteSession() {
        booking.setMeetingProvider(MeetingProvider.GOOGLE_MEET);
        booking.setMeetingUrl("https://meet.google.com/abc-defg-hij");
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        service.joinSession(bookingId, mentorUserId);

        assertEquals(BookingStatus.started, booking.getStatus());
        assertNull(booking.getEndTime());
    }

    @Test
    void completeMarksCompletedForPackageRedemption() {
        booking.setStatus(BookingStatus.started);
        booking.setStartTime(Instant.now().minusSeconds(600));
        booking.setPurchasedLearningPackageId(UUID.randomUUID());
        booking.setMeetingUrl("https://meet.google.com/abc-defg-hij");
        booking.setMeetingProvider(MeetingProvider.GOOGLE_MEET);
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findTopByBooking_IdOrderByCreatedAtDesc(bookingId))
                .thenReturn(Optional.empty());

        var result = service.completeSession(
                bookingId,
                mentorUserId,
                new CompleteSessionRequest("mentor")
        );

        assertEquals("completed", result.data().status());
        assertEquals(BookingStatus.completed, booking.getStatus());
        assertNotNull(booking.getEndTime());
    }

    @Test
    void reportCreatesSessionReportForParticipant() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));
        when(userRepository.findById(menteeUserId)).thenReturn(Optional.of(booking.getMentee()));
        when(sessionReportRepository.save(any(SessionReport.class))).thenAnswer(inv -> {
            SessionReport report = inv.getArgument(0);
            ReflectionTestUtils.setField(report, "id", UUID.randomUUID());
            return report;
        });

        var envelope = service.reportSession(
                bookingId,
                menteeUserId,
                new SessionReportRequest("technical_issue", "Can't hear audio")
        );

        assertEquals("TECHNICAL_ISSUE", envelope.data().category());
        assertEquals("received", envelope.data().status());
        ArgumentCaptor<SessionReport> captor = ArgumentCaptor.forClass(SessionReport.class);
        verify(sessionReportRepository).save(captor.capture());
        assertEquals(booking, captor.getValue().getBooking());
    }
}
