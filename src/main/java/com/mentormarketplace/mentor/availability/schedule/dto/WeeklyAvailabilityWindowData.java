package com.mentormarketplace.mentor.availability.schedule.dto;

import java.time.LocalTime;
import java.util.UUID;

public record WeeklyAvailabilityWindowData(
        UUID id,
        int dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        String timezone,
        int sessionDurationMinutes,
        int bufferMinutes,
        boolean active
) {
}
