package com.mentormarketplace.mentor.availability.schedule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.calendar.client.GoogleCalendarClient;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.BusyPeriod;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.FreeBusyResponse;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.TokenResponse;
import com.mentormarketplace.calendar.crypto.TokenEncryptionService;
import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.calendar.service.GoogleCalendarTokenService;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.config.GoogleOAuthProperties;
import com.mentormarketplace.config.SessionProperties;
import com.mentormarketplace.mentor.availability.schedule.dto.BookableSlotsData;
import com.mentormarketplace.mentor.availability.schedule.model.MentorWeeklyAvailabilityWindow;
import com.mentormarketplace.mentor.availability.schedule.repository.MentorWeeklyAvailabilityWindowRepository;
import com.mentormarketplace.mentor.availability.schedule.service.BookableSlotService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.user.model.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookableSlotServiceTest {

    @Mock MentorRepository mentorRepository;
    @Mock MentorWeeklyAvailabilityWindowRepository windowRepository;
    @Mock BookingRepository bookingRepository;
    @Mock MentorGoogleCalendarConnectionRepository connectionRepository;
    @Mock GoogleCalendarClient googleCalendarClient;

    BookableSlotService service;
    UUID mentorId;
    Mentor mentor;
    MentorGoogleCalendarConnection connection;
    String encryptedRefresh;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        TokenEncryptionService tokenEncryptionService = new TokenEncryptionService(
                new GoogleOAuthProperties("c", "s", "http://cb", Base64.getEncoder().encodeToString(key), "http://fe")
        );
        encryptedRefresh = tokenEncryptionService.encrypt("refresh");
        GoogleCalendarTokenService tokenService = new GoogleCalendarTokenService(
                connectionRepository, tokenEncryptionService, googleCalendarClient);
        service = new BookableSlotService(
                mentorRepository,
                windowRepository,
                bookingRepository,
                connectionRepository,
                tokenService,
                googleCalendarClient,
                new SessionProperties(10, 30, 60)
        );

        mentorId = UUID.randomUUID();
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        mentor = new Mentor();
        ReflectionTestUtils.setField(mentor, "id", mentorId);
        mentor.setUser(user);
        mentor.setHourlyRate(new BigDecimal("500"));

        connection = new MentorGoogleCalendarConnection();
        connection.setMentor(mentor);
        connection.setEncryptedRefreshToken(encryptedRefresh);
        connection.setStatus(GoogleCalendarConnectionStatus.CONNECTED);
        connection.setSelectedCalendarId("primary");
        connection.setGoogleSubject("sub");
        connection.setScopesGranted("s");
    }

    @Test
    void freeBusyAndBookingConflictsAreFilteredWithoutExposingDetails() {
        when(mentorRepository.findById(mentorId)).thenReturn(Optional.of(mentor));

        MentorWeeklyAvailabilityWindow window = new MentorWeeklyAvailabilityWindow();
        window.setMentor(mentor);
        window.setDayOfWeek(1);
        window.setStartTime(LocalTime.of(9, 0));
        window.setEndTime(LocalTime.of(12, 0));
        window.setTimezone("UTC");
        window.setSessionDurationMinutes(60);
        window.setBufferMinutes(0);
        window.setActive(true);
        when(windowRepository.findByMentor_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(mentorId))
                .thenReturn(List.of(window));

        Instant from = Instant.parse("2030-01-07T00:00:00Z");
        Instant to = Instant.parse("2030-01-08T00:00:00Z");
        Instant slot0900 = Instant.parse("2030-01-07T09:00:00Z");
        Instant slot1000 = Instant.parse("2030-01-07T10:00:00Z");

        Booking existing = new Booking();
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());
        existing.setStatus(BookingStatus.confirmed);
        existing.setScheduledTime(slot0900);
        when(bookingRepository.findByMentor_Id(mentorId)).thenReturn(List.of(existing));

        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));
        when(googleCalendarClient.refreshAccessToken("refresh"))
                .thenReturn(new TokenResponse("access", null, Instant.now().plusSeconds(3600), null, null));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(googleCalendarClient.queryFreeBusy(eq("access"), eq("primary"), any(), any()))
                .thenReturn(new FreeBusyResponse(List.of(
                        new BusyPeriod(slot1000, slot1000.plusSeconds(3600))
                )));

        BookableSlotsData data = service.listBookableSlots(mentorId, from, to);
        assertTrue(data.slots().stream().noneMatch(s -> s.startTime().equals(slot0900)));
        assertTrue(data.slots().stream().noneMatch(s -> s.startTime().equals(slot1000)));
        assertTrue(data.slots().stream().anyMatch(s -> s.startTime().equals(Instant.parse("2030-01-07T11:00:00Z"))));
    }

    @Test
    void assertSlotAvailableRejectsConflict() {
        when(windowRepository.findByMentor_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(mentorId))
                .thenReturn(List.of());
        when(bookingRepository.findByMentor_Id(mentorId)).thenReturn(List.of());
        when(mentorRepository.findById(mentorId)).thenReturn(Optional.of(mentor));
        when(connectionRepository.findByMentor_Id(mentorId)).thenReturn(Optional.of(connection));
        when(googleCalendarClient.refreshAccessToken("refresh"))
                .thenReturn(new TokenResponse("access", null, Instant.now().plusSeconds(3600), null, null));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Instant start = Instant.now().atZone(ZoneOffset.UTC).plusDays(2).withHour(12).withMinute(0).withSecond(0).withNano(0).toInstant();
        when(googleCalendarClient.queryFreeBusy(eq("access"), eq("primary"), any(), any()))
                .thenReturn(new FreeBusyResponse(List.of(
                        new BusyPeriod(start, start.plusSeconds(3600))
                )));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> service.assertSlotAvailable(mentorId, start, null)
        );
        assertEquals("Selected time is unavailable on the mentor's calendar", ex.getMessage());
    }
}
