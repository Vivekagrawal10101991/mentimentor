package com.mentormarketplace.mentor.availability.schedule.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public record WeeklyAvailabilityWindowRequest(
        @NotNull @Min(1) @Max(7) Integer dayOfWeek,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @Min(15) @Max(240) Integer sessionDurationMinutes,
        @Min(0) @Max(120) Integer bufferMinutes
) {
}
