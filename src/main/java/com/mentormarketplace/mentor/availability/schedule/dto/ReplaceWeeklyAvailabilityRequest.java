package com.mentormarketplace.mentor.availability.schedule.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ReplaceWeeklyAvailabilityRequest(
        @NotBlank String timezone,
        @NotNull @Valid List<WeeklyAvailabilityWindowRequest> windows
) {
}
