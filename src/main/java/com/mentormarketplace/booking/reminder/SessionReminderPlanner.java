package com.mentormarketplace.booking.reminder;

import com.mentormarketplace.booking.model.Booking;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Hook points for future session reminders (1 hour / 10 minutes before class).
 * Does not send notifications yet — reuses existing booking data so a later
 * scheduled job can emit reminders without a new microservice.
 */
@Component
public class SessionReminderPlanner {

    public List<ReminderPlan> planFor(Booking booking) {
        Instant start = booking.getScheduledTime() != null
                ? booking.getScheduledTime()
                : booking.getStartTime();
        if (start == null) {
            return List.of();
        }
        List<ReminderPlan> plans = new ArrayList<>(2);
        plans.add(new ReminderPlan("SESSION_1H", start.minus(Duration.ofHours(1)), start));
        plans.add(new ReminderPlan("SESSION_10M", start.minus(Duration.ofMinutes(10)), start));
        return plans;
    }

    public record ReminderPlan(String code, Instant fireAt, Instant sessionStart) {
    }
}
