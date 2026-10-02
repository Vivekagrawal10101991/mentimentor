package com.mentormarketplace.notification.job;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.reminder.SessionReminderPlanner;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.NotificationRelatedEntityType;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.service.NotificationPort;
import com.mentormarketplace.notification.support.BookingNotificationVariables;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Emits session reminder notifications using {@link SessionReminderPlanner}.
 * Idempotent via notification delivery keys. Skips duplicate email when Calendar
 * already owns reminders for the booking.
 */
@Component
public class SessionReminderJob {

    private static final Logger log = LoggerFactory.getLogger(SessionReminderJob.class);

    private final BookingRepository bookingRepository;
    private final SessionReminderPlanner reminderPlanner;
    private final NotificationPort notificationService;
    private final BookingNotificationVariables bookingVars;

    public SessionReminderJob(
            BookingRepository bookingRepository,
            SessionReminderPlanner reminderPlanner,
            NotificationPort notificationService,
            BookingNotificationVariables bookingVars
    ) {
        this.bookingRepository = bookingRepository;
        this.reminderPlanner = reminderPlanner;
        this.notificationService = notificationService;
        this.bookingVars = bookingVars;
    }

    @Scheduled(fixedDelayString = "${app.notification.reminder-poll-ms:60000}")
    @Transactional
    public void pollReminders() {
        Instant now = Instant.now();
        Instant horizon = now.plusSeconds(25 * 60 * 60);
        List<Booking> upcoming = bookingRepository.findConfirmedStartingBetween(now.minusSeconds(60), horizon);
        for (Booking booking : upcoming) {
            try {
                emitForBooking(booking, now);
            } catch (Exception ex) {
                log.warn("Reminder emit failed bookingId={}: {}", booking.getId(), ex.getMessage());
            }
        }
    }

    private void emitForBooking(Booking booking, Instant now) {
        boolean calendarHandles = booking.getGoogleCalendarEventId() != null
                && !booking.getGoogleCalendarEventId().isBlank();
        var vars = bookingVars.forBooking(booking);
        List<UUID> recipients = new ArrayList<>();
        if (booking.getMentee() != null) {
            recipients.add(booking.getMentee().getId());
        }
        if (booking.getMentor() != null && booking.getMentor().getUser() != null) {
            recipients.add(booking.getMentor().getUser().getId());
        }

        for (SessionReminderPlanner.ReminderPlan plan : reminderPlanner.planFor(booking)) {
            if (plan.fireAt().isAfter(now)) {
                continue;
            }
            // Don't fire more than 30 minutes late
            if (plan.fireAt().isBefore(now.minusSeconds(30 * 60))) {
                continue;
            }
            NotificationEventType event = switch (plan.code()) {
                case "SESSION_24H" -> NotificationEventType.SESSION_REMINDER_24H;
                case "SESSION_10M" -> NotificationEventType.SESSION_REMINDER_10M;
                case "SESSION_1H" -> NotificationEventType.SESSION_REMINDER_24H; // legacy code mapping
                default -> null;
            };
            if (event == null || recipients.isEmpty()) {
                continue;
            }
            notificationService.notify(NotificationDispatchRequest.builder(event)
                    .recipients(recipients)
                    .related(NotificationRelatedEntityType.BOOKING, booking.getId())
                    .actionPath("/bookings/" + booking.getId() + "/session")
                    .variables(vars)
                    .calendarAlreadyHandled(calendarHandles)
                    .build());
        }
    }
}
