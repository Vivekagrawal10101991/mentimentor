package com.mentormarketplace.calendar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.meeting.SessionJoinWindowCalculator;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.BookingType;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.calendar.client.GoogleAuthRevokedException;
import com.mentormarketplace.calendar.client.GoogleCalendarClient;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.CalendarEventResponse;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.TokenResponse;
import com.mentormarketplace.calendar.crypto.TokenEncryptionService;
import com.mentormarketplace.calendar.model.CalendarSyncStatus;
import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.config.GoogleOAuthProperties;
import com.mentormarketplace.config.SessionProperties;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarSyncServiceTest {

    @Mock BookingRepository bookingRepository;
    @Mock MentorGoogleCalendarConnectionRepository connectionRepository;
    @Mock GoogleCalendarClient googleCalendarClient;

    TokenEncryptionService tokenEncryptionService;
    GoogleCalendarTokenService tokenService;
    GoogleCalendarSyncService syncService;

    UUID bookingId;
    UUID mentorId;
    Booking booking;
    MentorGoogleCalendarConnection connection;
    String encryptedRefresh;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        for (int i = 0; i < 32; i++) {
            key[i] = (byte) (i + 1);
        }
        tokenEncryptionService = new TokenEncryptionService(
                new GoogleOAuthProperties("c", "s", "http://cb", Base64.getEncoder().encodeToString(key), "http://fe")
        );
        encryptedRefresh = tokenEncryptionService.encrypt("refresh");
        tokenService = new GoogleCalendarTokenService(
                connectionRepository, tokenEncryptionService, googleCalendarClient);
        syncService = new GoogleCalendarSyncService(
                bookingRepository,
                tokenService,
                googleCalendarClient,
                new SessionJoinWindowCalculator(new SessionProperties(10, 30, 60)),
                new SessionProperties(10, 30, 60)
        );

        bookingId = UUID.randomUUID();
        mentorId = UUID.randomUUID();

        User mentee = new User();
        ReflectionTestUtils.setField(mentee, "id", UUID.randomUUID());
        mentee.setFirstName("Ada");
        mentee.setEmail("ada@example.com");

        User mentorUser = new User();
        ReflectionTestUtils.setField(mentorUser, "id", UUID.randomUUID());
        mentorUser.setFirstName("Maya");
        mentorUser.setTimezone("Asia/Kolkata");

        Mentor mentor = new Mentor();
        ReflectionTestUtils.setField(mentor, "id", mentorId);
        mentor.setUser(mentorUser);
        mentor.setHourlyRate(new BigDecimal("1000"));

        booking = new Booking();
        ReflectionTestUtils.setField(booking, "id", bookingId);
        booking.setMentee(mentee);
        booking.setMentor(mentor);
        booking.setType(BookingType.SCHEDULED);
        booking.setStatus(BookingStatus.confirmed);
        booking.setScheduledTime(Instant.parse("2030-01-15T10:00:00Z"));
        booking.setNotes("Algebra");
        booking.setCalendarSyncStatus(CalendarSyncStatus.NONE);

        connection = new MentorGoogleCalendarConnection();
        ReflectionTestUtils.setField(connection, "id", UUID.randomUUID());
        connection.setMentor(mentor);
        connection.setGoogleSubject("sub-1");
        connection.setGoogleEmail("maya@gmail.com");
        connection.setEncryptedRefreshToken(encryptedRefresh);
        connection.setScopesGranted(GoogleCalendarConnectionService.SCOPES);
        connection.setSelectedCalendarId(MentorGoogleCalendarConnection.PRIMARY_CALENDAR_ID);
        connection.setStatus(GoogleCalendarConnectionStatus.CONNECTED);
    }

    @Test
    void bookingCreatesCalendarEventAndMeet() {
        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));
        when(googleCalendarClient.refreshAccessToken("refresh"))
                .thenReturn(new TokenResponse("access", null, Instant.now().plusSeconds(3600), null, null));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(googleCalendarClient.insertEvent(eq("access"), eq("primary"), any(), eq(true)))
                .thenReturn(new CalendarEventResponse(
                        "evt-1",
                        "https://calendar.google.com/event",
                        "https://meet.google.com/abc-defg-hij",
                        "conf-1",
                        "success",
                        "https://meet.google.com/abc-defg-hij"
                ));

        Booking result = syncService.syncBooking(booking);

        assertEquals("evt-1", result.getGoogleCalendarEventId());
        assertEquals("https://meet.google.com/abc-defg-hij", result.getMeetingUrl());
        assertEquals(CalendarSyncStatus.SYNCED, result.getCalendarSyncStatus());
        verify(googleCalendarClient, times(1)).insertEvent(anyString(), anyString(), any(), anyBoolean());
    }

    @Test
    void pendingConferenceLeavesPendingStatus() {
        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));
        when(googleCalendarClient.refreshAccessToken("refresh"))
                .thenReturn(new TokenResponse("access", null, Instant.now().plusSeconds(3600), null, null));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(googleCalendarClient.insertEvent(eq("access"), eq("primary"), any(), eq(true)))
                .thenReturn(new CalendarEventResponse(
                        "evt-1", "https://calendar.google.com/event", null, null, "pending", null));

        Booking result = syncService.syncBooking(booking);

        assertEquals("evt-1", result.getGoogleCalendarEventId());
        assertEquals(CalendarSyncStatus.PENDING, result.getCalendarSyncStatus());
    }

    @Test
    void duplicateSyncDoesNotInsertAgainWhenAlreadySynced() {
        booking.setGoogleCalendarEventId("evt-1");
        booking.setMeetingUrl("https://meet.google.com/abc-defg-hij");
        booking.setCalendarSyncStatus(CalendarSyncStatus.SYNCED);
        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));

        Booking result = syncService.syncBooking(booking);

        assertEquals("evt-1", result.getGoogleCalendarEventId());
        verify(googleCalendarClient, never()).insertEvent(anyString(), anyString(), any(), anyBoolean());
    }

    @Test
    void pendingThenSuccessfulConferenceOnRetry() {
        booking.setGoogleCalendarEventId("evt-1");
        booking.setGoogleMeetRequestId("mm-req");
        booking.setCalendarSyncStatus(CalendarSyncStatus.PENDING);

        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));
        when(googleCalendarClient.refreshAccessToken("refresh"))
                .thenReturn(new TokenResponse("access", null, Instant.now().plusSeconds(3600), null, null));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(googleCalendarClient.updateEvent(eq("access"), eq("primary"), eq("evt-1"), any(), eq(true)))
                .thenReturn(new CalendarEventResponse("evt-1", "link", null, null, "pending", null));
        when(googleCalendarClient.getEvent("access", "primary", "evt-1"))
                .thenReturn(new CalendarEventResponse(
                        "evt-1",
                        "link",
                        "https://meet.google.com/xyz-abcd-efg",
                        "conf-9",
                        "success",
                        "https://meet.google.com/xyz-abcd-efg"
                ));

        Booking result = syncService.syncBooking(booking);

        assertEquals(CalendarSyncStatus.SYNCED, result.getCalendarSyncStatus());
        assertEquals("https://meet.google.com/xyz-abcd-efg", result.getMeetingUrl());
        verify(googleCalendarClient, never()).insertEvent(anyString(), anyString(), any(), anyBoolean());
    }

    @Test
    void revokedAuthMarksRequiresReauth() {
        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));
        when(googleCalendarClient.refreshAccessToken("refresh"))
                .thenThrow(new GoogleAuthRevokedException("invalid_grant"));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Booking result = syncService.syncBooking(booking);

        assertEquals(CalendarSyncStatus.REQUIRES_REAUTH, result.getCalendarSyncStatus());
        assertEquals(GoogleCalendarConnectionStatus.REQUIRES_REAUTH, connection.getStatus());
    }

    @Test
    void cancelRemovesJoinAvailability() {
        booking.setGoogleCalendarEventId("evt-1");
        booking.setMeetingUrl("https://meet.google.com/abc-defg-hij");
        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));
        when(googleCalendarClient.refreshAccessToken("refresh"))
                .thenReturn(new TokenResponse("access", null, Instant.now().plusSeconds(3600), null, null));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        syncService.cancelCalendarEvent(booking);

        assertTrue(booking.getMeetingUrl() == null || booking.getMeetingUrl().isBlank());
        assertEquals(CalendarSyncStatus.NONE, booking.getCalendarSyncStatus());
        verify(googleCalendarClient).cancelEvent("access", "primary", "evt-1");
    }
}
