package com.mentormarketplace.calendar.service;

import com.mentormarketplace.booking.meeting.SessionJoinWindowCalculator;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.MeetingProvider;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.service.BookingContractMapper;
import com.mentormarketplace.calendar.client.GoogleAuthRevokedException;
import com.mentormarketplace.calendar.client.GoogleCalendarClient;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.CalendarEventRequest;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.CalendarEventResponse;
import com.mentormarketplace.calendar.model.CalendarSyncStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.SessionProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Synchronizes confirmed bookings to Google Calendar + Meet.
 * MentiMentor Booking is the source of truth; Calendar is a sync target.
 * Idempotent: bookingId → at most one Calendar event → one Meet conference.
 */
@Service
public class GoogleCalendarSyncService implements GoogleCalendarSyncPort {

    private static final Logger log = LoggerFactory.getLogger(GoogleCalendarSyncService.class);

    private final BookingRepository bookingRepository;
    private final GoogleCalendarTokenService tokenService;
    private final GoogleCalendarClient googleCalendarClient;
    private final SessionJoinWindowCalculator joinWindowCalculator;
    private final SessionProperties sessionProperties;

    public GoogleCalendarSyncService(
            BookingRepository bookingRepository,
            GoogleCalendarTokenService tokenService,
            GoogleCalendarClient googleCalendarClient,
            SessionJoinWindowCalculator joinWindowCalculator,
            SessionProperties sessionProperties
    ) {
        this.bookingRepository = bookingRepository;
        this.tokenService = tokenService;
        this.googleCalendarClient = googleCalendarClient;
        this.joinWindowCalculator = joinWindowCalculator;
        this.sessionProperties = sessionProperties;
    }

    /**
     * Create or refresh the Calendar event + Meet for a confirmed booking.
     * Safe to call repeatedly; will not create duplicate events.
     */
    @Transactional
    public Booking syncBooking(UUID bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
        return syncBooking(booking);
    }

    @Transactional
    public Booking syncBooking(Booking booking) {
        if (booking.getStatus() != BookingStatus.confirmed
                && booking.getStatus() != BookingStatus.started) {
            throw new BadRequestException(
                    "Calendar sync requires a confirmed or started booking; status=" + booking.getStatus());
        }
        if (booking.getScheduledTime() == null && booking.getType() != null) {
            // Instant sessions may lack scheduledTime; use start/created.
        }

        MentorGoogleCalendarConnection connection;
        try {
            connection = tokenService.requireConnectionForMentor(booking.getMentor().getId());
        } catch (BadRequestException e) {
            booking.setCalendarSyncStatus(CalendarSyncStatus.FAILED);
            booking.setCalendarSyncError(truncate("Mentor Google Calendar is not connected"));
            return bookingRepository.save(booking);
        }

        if (booking.getCalendarSyncStatus() == CalendarSyncStatus.SYNCED
                && booking.hasMeetingLink()
                && booking.getGoogleCalendarEventId() != null) {
            return booking;
        }

        try {
            GoogleCalendarTokenService.AccessContext access = tokenService.requireAccess(connection);
            Instant start = resolveStart(booking);
            Instant end = start.plus(Duration.ofMinutes(sessionProperties.defaultDurationMinutes()));
            String timezone = booking.getMentor().getUser().getTimezone() != null
                    ? booking.getMentor().getUser().getTimezone()
                    : "UTC";

            String meetRequestId = booking.getGoogleMeetRequestId();
            if (meetRequestId == null || meetRequestId.isBlank()) {
                meetRequestId = "mm-" + booking.getId().toString().replace("-", "");
                booking.setGoogleMeetRequestId(meetRequestId);
            }

            CalendarEventRequest request = new CalendarEventRequest(
                    buildSummary(booking),
                    buildDescription(booking),
                    start,
                    end,
                    timezone,
                    connection.getGoogleEmail(),
                    blankToNull(booking.getMentee().getEmail()),
                    meetRequestId
            );

            CalendarEventResponse event;
            String calendarId = connection.getSelectedCalendarId();

            if (booking.getGoogleCalendarEventId() != null && !booking.getGoogleCalendarEventId().isBlank()) {
                event = googleCalendarClient.updateEvent(
                        access.accessToken(),
                        calendarId,
                        booking.getGoogleCalendarEventId(),
                        request,
                        true
                );
                // If Meet still pending, poll getEvent.
                if (!event.hasMeetJoinUrl() || event.isConferencePending()) {
                    event = googleCalendarClient.getEvent(
                            access.accessToken(), calendarId, booking.getGoogleCalendarEventId());
                }
            } else {
                event = googleCalendarClient.insertEvent(
                        access.accessToken(),
                        calendarId,
                        request,
                        true
                );
                booking.setGoogleCalendarEventId(event.eventId());
            }

            applyEventResult(booking, event);

            if (booking.hasMeetingLink()) {
                booking.setCalendarSyncStatus(CalendarSyncStatus.SYNCED);
                booking.setCalendarSyncError(null);
                booking.setCalendarSyncedAt(Instant.now());
            } else {
                booking.setCalendarSyncStatus(CalendarSyncStatus.PENDING);
                booking.setCalendarSyncError("Google Meet conference is still being created");
            }

            booking.setMeetingProvider(MeetingProvider.GOOGLE_MEET);
            Booking saved = bookingRepository.save(booking);
            log.info(
                    "Calendar sync bookingId={} status={} eventIdPresent={}",
                    saved.getId(),
                    saved.getCalendarSyncStatus(),
                    saved.getGoogleCalendarEventId() != null
            );
            return saved;
        } catch (GoogleAuthRevokedException e) {
            tokenService.markRequiresReauth(connection, e.getMessage());
            booking.setCalendarSyncStatus(CalendarSyncStatus.REQUIRES_REAUTH);
            booking.setCalendarSyncError(truncate("Google Calendar connection needs to be renewed"));
            return bookingRepository.save(booking);
        } catch (Exception e) {
            log.error(
                    "Calendar sync failed bookingId={} cause={}",
                    booking.getId(),
                    e.getClass().getSimpleName()
            );
            booking.setCalendarSyncStatus(CalendarSyncStatus.FAILED);
            booking.setCalendarSyncError(truncate(
                    e.getMessage() != null ? e.getMessage() : "Calendar sync failed"));
            return bookingRepository.save(booking);
        }
    }

    @Transactional
    public Booking updateEventForReschedule(Booking booking) {
        if (booking.getGoogleCalendarEventId() == null || booking.getGoogleCalendarEventId().isBlank()) {
            return syncBooking(booking);
        }
        MentorGoogleCalendarConnection connection = tokenService.requireConnectionForMentor(
                booking.getMentor().getId());
        try {
            GoogleCalendarTokenService.AccessContext access = tokenService.requireAccess(connection);
            Instant start = resolveStart(booking);
            Instant end = start.plus(Duration.ofMinutes(sessionProperties.defaultDurationMinutes()));
            String timezone = booking.getMentor().getUser().getTimezone() != null
                    ? booking.getMentor().getUser().getTimezone()
                    : "UTC";

            CalendarEventRequest request = new CalendarEventRequest(
                    buildSummary(booking),
                    buildDescription(booking),
                    start,
                    end,
                    timezone,
                    connection.getGoogleEmail(),
                    blankToNull(booking.getMentee().getEmail()),
                    booking.getGoogleMeetRequestId()
            );

            CalendarEventResponse event = googleCalendarClient.updateEvent(
                    access.accessToken(),
                    connection.getSelectedCalendarId(),
                    booking.getGoogleCalendarEventId(),
                    request,
                    true
            );
            applyEventResult(booking, event);
            if (booking.hasMeetingLink()) {
                booking.setCalendarSyncStatus(CalendarSyncStatus.SYNCED);
                booking.setCalendarSyncError(null);
                booking.setCalendarSyncedAt(Instant.now());
            } else {
                booking.setCalendarSyncStatus(CalendarSyncStatus.PENDING);
            }
            return bookingRepository.save(booking);
        } catch (GoogleAuthRevokedException e) {
            tokenService.markRequiresReauth(connection, e.getMessage());
            booking.setCalendarSyncStatus(CalendarSyncStatus.REQUIRES_REAUTH);
            booking.setCalendarSyncError(truncate("Google Calendar connection needs to be renewed"));
            return bookingRepository.save(booking);
        }
    }

    @Transactional
    public void cancelCalendarEvent(Booking booking) {
        if (booking.getGoogleCalendarEventId() == null || booking.getGoogleCalendarEventId().isBlank()) {
            booking.setMeetingUrl(null);
            booking.setCalendarSyncStatus(CalendarSyncStatus.NONE);
            booking.setCalendarSyncError(null);
            return;
        }
        try {
            MentorGoogleCalendarConnection connection =
                    tokenService.requireConnectionForMentor(booking.getMentor().getId());
            GoogleCalendarTokenService.AccessContext access = tokenService.requireAccess(connection);
            googleCalendarClient.cancelEvent(
                    access.accessToken(),
                    connection.getSelectedCalendarId(),
                    booking.getGoogleCalendarEventId()
            );
        } catch (GoogleAuthRevokedException e) {
            log.warn("Could not cancel Calendar event; connection requires reauth bookingId={}", booking.getId());
        } catch (Exception e) {
            log.warn(
                    "Could not cancel Calendar event bookingId={} cause={}",
                    booking.getId(),
                    e.getClass().getSimpleName()
            );
        }
        // Keep Calendar ids for audit; clear join availability.
        booking.setMeetingUrl(null);
        booking.setCalendarSyncStatus(CalendarSyncStatus.NONE);
        booking.setCalendarSyncError(null);
    }

    private void applyEventResult(Booking booking, CalendarEventResponse event) {
        if (event.eventId() != null) {
            booking.setGoogleCalendarEventId(event.eventId());
        }
        if (event.htmlLink() != null) {
            booking.setGoogleCalendarHtmlLink(event.htmlLink());
        }
        if (event.conferenceId() != null) {
            booking.setGoogleMeetConferenceId(event.conferenceId());
        }
        if (event.hasMeetJoinUrl()) {
            booking.setMeetingUrl(event.meetJoinUrl());
            booking.setMeetingProvider(MeetingProvider.GOOGLE_MEET);
        }
    }

    private Instant resolveStart(Booking booking) {
        return joinWindowCalculator.resolveScheduledStart(booking);
    }

    private String buildSummary(Booking booking) {
        String topic = blankToNull(booking.getNotes());
        if (topic != null) {
            return "MentiMentor: " + topic;
        }
        return "MentiMentor session";
    }

    private String buildDescription(Booking booking) {
        String mentorName = BookingContractMapper.displayName(booking.getMentor().getUser());
        String learnerName = BookingContractMapper.displayName(booking.getMentee());
        String topic = blankToNull(booking.getNotes());
        String sessionUrl = "/bookings/" + booking.getId() + "/session";

        StringBuilder sb = new StringBuilder();
        sb.append("MentiMentor session\n");
        sb.append("Mentor: ").append(mentorName).append('\n');
        sb.append("Learner: ").append(learnerName).append('\n');
        if (topic != null) {
            sb.append("Topic: ").append(topic).append('\n');
        }
        sb.append("Session: ").append(sessionUrl).append('\n');
        sb.append("\nJoin from MentiMentor when the class window opens.");
        return sb.toString();
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= 512 ? message : message.substring(0, 512);
    }
}
