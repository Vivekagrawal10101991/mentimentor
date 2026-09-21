package com.mentormarketplace.mentor.availability.schedule.service;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.calendar.client.GoogleAuthRevokedException;
import com.mentormarketplace.calendar.client.GoogleCalendarClient;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.BusyPeriod;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.FreeBusyResponse;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.calendar.service.GoogleCalendarTokenService;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.SessionProperties;
import com.mentormarketplace.mentor.availability.schedule.dto.BookableSlotData;
import com.mentormarketplace.mentor.availability.schedule.dto.BookableSlotsData;
import com.mentormarketplace.mentor.availability.schedule.model.MentorWeeklyAvailabilityWindow;
import com.mentormarketplace.mentor.availability.schedule.repository.MentorWeeklyAvailabilityWindowRepository;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bookable slots = weekly availability ∩ existing bookings ∩ Google free/busy.
 * Conflicting Google event details are never exposed.
 */
@Service
public class BookableSlotService implements BookableSlotPort {

    private static final Logger log = LoggerFactory.getLogger(BookableSlotService.class);

    private static final Set<BookingStatus> BLOCKING_STATUSES = EnumSet.of(
            BookingStatus.payment_pending,
            BookingStatus.confirmed,
            BookingStatus.started
    );

    private final MentorRepository mentorRepository;
    private final MentorWeeklyAvailabilityWindowRepository windowRepository;
    private final BookingRepository bookingRepository;
    private final MentorGoogleCalendarConnectionRepository connectionRepository;
    private final GoogleCalendarTokenService tokenService;
    private final GoogleCalendarClient googleCalendarClient;
    private final SessionProperties sessionProperties;

    public BookableSlotService(
            MentorRepository mentorRepository,
            MentorWeeklyAvailabilityWindowRepository windowRepository,
            BookingRepository bookingRepository,
            MentorGoogleCalendarConnectionRepository connectionRepository,
            GoogleCalendarTokenService tokenService,
            GoogleCalendarClient googleCalendarClient,
            SessionProperties sessionProperties
    ) {
        this.mentorRepository = mentorRepository;
        this.windowRepository = windowRepository;
        this.bookingRepository = bookingRepository;
        this.connectionRepository = connectionRepository;
        this.tokenService = tokenService;
        this.googleCalendarClient = googleCalendarClient;
        this.sessionProperties = sessionProperties;
    }

    @Transactional(readOnly = true)
    public BookableSlotsData listBookableSlots(UUID mentorId, Instant from, Instant to) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found: " + mentorId));
        if (from == null || to == null || !to.isAfter(from)) {
            throw new BadRequestException("from/to range is required and to must be after from");
        }
        if (Duration.between(from, to).toDays() > 31) {
            throw new BadRequestException("Slot range cannot exceed 31 days");
        }

        List<MentorWeeklyAvailabilityWindow> windows =
                windowRepository.findByMentor_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(mentorId);
        int durationMinutes = windows.isEmpty()
                ? sessionProperties.defaultDurationMinutes()
                : windows.getFirst().getSessionDurationMinutes();

        List<BookableSlotData> candidates = expandWeeklyWindows(windows, from, to, durationMinutes);
        List<BusyPeriod> bookingBusy = loadBookingBusy(mentorId, from, to, durationMinutes, null);
        List<BusyPeriod> googleBusy = loadGoogleBusy(mentor, from, to);

        List<BookableSlotData> open = candidates.stream()
                .filter(slot -> !overlapsAny(slot.startTime(), slot.endTime(), bookingBusy))
                .filter(slot -> !overlapsAny(slot.startTime(), slot.endTime(), googleBusy))
                .toList();

        return new BookableSlotsData(mentorId, from, to, durationMinutes, open);
    }

    /**
     * Server-side conflict check before confirming / rescheduling a booking.
     *
     * @param excludeBookingId booking to ignore (for reschedule), may be null
     */
    @Transactional(readOnly = true)
    public void assertSlotAvailable(UUID mentorId, Instant start, UUID excludeBookingId) {
        if (start == null) {
            throw new BadRequestException("scheduledStartTime is required");
        }
        Instant end = start.plus(Duration.ofMinutes(sessionProperties.defaultDurationMinutes()));
        Instant from = start.minus(Duration.ofHours(1));
        Instant to = end.plus(Duration.ofHours(1));

        List<MentorWeeklyAvailabilityWindow> windows =
                windowRepository.findByMentor_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(mentorId);
        if (!windows.isEmpty()) {
            boolean inWeekly = expandWeeklyWindows(
                    windows, start.minus(Duration.ofMinutes(1)), end.plus(Duration.ofMinutes(1)),
                    sessionProperties.defaultDurationMinutes()
            ).stream().anyMatch(s -> s.startTime().equals(start));
            // Also accept if start falls inside a weekly window (even if not on grid).
            if (!inWeekly && !fallsInsideWeeklyWindow(windows, start, end)) {
                throw new BadRequestException("Selected time is outside mentor weekly availability");
            }
        }

        List<BusyPeriod> bookingBusy = loadBookingBusy(
                mentorId, from, to, sessionProperties.defaultDurationMinutes(), excludeBookingId);
        if (overlapsAny(start, end, bookingBusy)) {
            throw new BadRequestException("Selected time conflicts with an existing booking");
        }

        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found: " + mentorId));
        List<BusyPeriod> googleBusy = loadGoogleBusy(mentor, from, to);
        if (overlapsAny(start, end, googleBusy)) {
            throw new BadRequestException("Selected time is unavailable on the mentor's calendar");
        }
    }

    private boolean fallsInsideWeeklyWindow(
            List<MentorWeeklyAvailabilityWindow> windows,
            Instant start,
            Instant end
    ) {
        for (MentorWeeklyAvailabilityWindow window : windows) {
            ZoneId zone = ZoneId.of(window.getTimezone());
            ZonedDateTime zStart = start.atZone(zone);
            if (zStart.getDayOfWeek().getValue() != window.getDayOfWeek()) {
                continue;
            }
            LocalTime localStart = zStart.toLocalTime();
            LocalTime localEnd = end.atZone(zone).toLocalTime();
            if (!localStart.isBefore(window.getStartTime()) && !localEnd.isAfter(window.getEndTime())) {
                return true;
            }
        }
        return false;
    }

    private List<BookableSlotData> expandWeeklyWindows(
            List<MentorWeeklyAvailabilityWindow> windows,
            Instant from,
            Instant to,
            int defaultDuration
    ) {
        List<BookableSlotData> slots = new ArrayList<>();
        for (MentorWeeklyAvailabilityWindow window : windows) {
            ZoneId zone = ZoneId.of(window.getTimezone());
            int duration = window.getSessionDurationMinutes() > 0
                    ? window.getSessionDurationMinutes()
                    : defaultDuration;
            int step = duration + Math.max(0, window.getBufferMinutes());
            LocalDate day = from.atZone(zone).toLocalDate().minusDays(1);
            LocalDate endDay = to.atZone(zone).toLocalDate().plusDays(1);
            for (LocalDate d = day; !d.isAfter(endDay); d = d.plusDays(1)) {
                if (d.getDayOfWeek().getValue() != window.getDayOfWeek()) {
                    continue;
                }
                LocalDateTime cursor = LocalDateTime.of(d, window.getStartTime());
                LocalDateTime windowEnd = LocalDateTime.of(d, window.getEndTime());
                while (!cursor.plusMinutes(duration).isAfter(windowEnd)) {
                    Instant slotStart = cursor.atZone(zone).toInstant();
                    Instant slotEnd = slotStart.plus(Duration.ofMinutes(duration));
                    if (!slotStart.isBefore(from) && slotEnd.isBefore(to.plusMillis(1)) && !slotStart.isBefore(Instant.now())) {
                        slots.add(new BookableSlotData(slotStart, slotEnd));
                    }
                    cursor = cursor.plusMinutes(step);
                }
            }
        }
        return slots;
    }

    private List<BusyPeriod> loadBookingBusy(
            UUID mentorId,
            Instant from,
            Instant to,
            int durationMinutes,
            UUID excludeBookingId
    ) {
        List<Booking> bookings = bookingRepository.findByMentor_Id(mentorId);
        List<BusyPeriod> busy = new ArrayList<>();
        for (Booking booking : bookings) {
            if (excludeBookingId != null && excludeBookingId.equals(booking.getId())) {
                continue;
            }
            if (!BLOCKING_STATUSES.contains(booking.getStatus())) {
                continue;
            }
            Instant start = booking.getScheduledTime() != null
                    ? booking.getScheduledTime()
                    : booking.getStartTime();
            if (start == null) {
                continue;
            }
            Instant end = start.plus(Duration.ofMinutes(durationMinutes));
            if (end.isBefore(from) || start.isAfter(to)) {
                continue;
            }
            busy.add(new BusyPeriod(start, end));
        }
        return busy;
    }

    private List<BusyPeriod> loadGoogleBusy(Mentor mentor, Instant from, Instant to) {
        var connectionOpt = connectionRepository.findByMentor_Id(mentor.getId());
        if (connectionOpt.isEmpty() || !connectionOpt.get().isUsable()) {
            return List.of();
        }
        MentorGoogleCalendarConnection connection = connectionOpt.get();
        try {
            GoogleCalendarTokenService.AccessContext access = tokenService.requireAccess(connection);
            FreeBusyResponse response = googleCalendarClient.queryFreeBusy(
                    access.accessToken(),
                    connection.getSelectedCalendarId(),
                    from,
                    to
            );
            return response.busyPeriods();
        } catch (GoogleAuthRevokedException e) {
            tokenService.markRequiresReauth(connection, e.getMessage());
            log.warn("Google free/busy requires reauth for mentor {}", mentor.getId());
            return List.of();
        } catch (Exception e) {
            log.warn(
                    "Google free/busy failed for mentor {} cause={}",
                    mentor.getId(),
                    e.getClass().getSimpleName()
            );
            return List.of();
        }
    }

    private static boolean overlapsAny(Instant start, Instant end, List<BusyPeriod> busy) {
        for (BusyPeriod period : busy) {
            if (start.isBefore(period.end()) && end.isAfter(period.start())) {
                return true;
            }
        }
        return false;
    }
}
