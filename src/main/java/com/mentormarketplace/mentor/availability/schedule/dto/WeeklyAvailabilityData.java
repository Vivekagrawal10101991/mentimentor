package com.mentormarketplace.mentor.availability.schedule.dto;

import java.util.List;

public record WeeklyAvailabilityData(
        String timezone,
        List<WeeklyAvailabilityWindowData> windows
) {
}
