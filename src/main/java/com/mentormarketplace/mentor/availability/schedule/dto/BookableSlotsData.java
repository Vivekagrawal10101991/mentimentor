package com.mentormarketplace.mentor.availability.schedule.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BookableSlotsData(
        UUID mentorId,
        Instant from,
        Instant to,
        int sessionDurationMinutes,
        List<BookableSlotData> slots
) {
}
