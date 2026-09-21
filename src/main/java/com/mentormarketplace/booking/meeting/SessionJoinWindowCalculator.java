package com.mentormarketplace.booking.meeting;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.config.SessionProperties;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Computes when participants may join a live class.
 * Uses configured early/late windows around the scheduled session.
 */
@Component
public class SessionJoinWindowCalculator {

    private final SessionProperties sessionProperties;

    public SessionJoinWindowCalculator(SessionProperties sessionProperties) {
        this.sessionProperties = sessionProperties;
    }

    public JoinWindow compute(Booking booking, Instant now) {
        Instant scheduledStart = resolveScheduledStart(booking);
        int durationMinutes = sessionProperties.defaultDurationMinutes();
        Instant scheduledEnd = booking.getEndTime() != null
                ? booking.getEndTime()
                : scheduledStart.plus(Duration.ofMinutes(durationMinutes));

        Instant opensAt = scheduledStart.minus(Duration.ofMinutes(sessionProperties.joinEarlyMinutes()));
        Instant closesAt = scheduledEnd.plus(Duration.ofMinutes(sessionProperties.joinLateMinutes()));

        // Once the session has actually started (OTP or join recorded), stay open until closesAt.
        boolean inWindow = !now.isBefore(opensAt) && !now.isAfter(closesAt);
        String reason;
        if (inWindow) {
            reason = "open";
        } else if (now.isBefore(opensAt)) {
            reason = "too_early";
        } else {
            reason = "too_late";
        }

        return new JoinWindow(
                now,
                scheduledStart,
                scheduledEnd,
                opensAt,
                closesAt,
                durationMinutes,
                inWindow,
                reason
        );
    }

    public Instant resolveScheduledStart(Booking booking) {
        if (booking.getScheduledTime() != null) {
            return booking.getScheduledTime();
        }
        if (booking.getStartTime() != null) {
            return booking.getStartTime();
        }
        return booking.getCreatedAt() != null ? booking.getCreatedAt() : Instant.now();
    }

    public record JoinWindow(
            Instant serverNow,
            Instant scheduledStart,
            Instant scheduledEnd,
            Instant opensAt,
            Instant closesAt,
            int durationMinutes,
            boolean canJoinByTime,
            String reason
    ) {
    }
}
