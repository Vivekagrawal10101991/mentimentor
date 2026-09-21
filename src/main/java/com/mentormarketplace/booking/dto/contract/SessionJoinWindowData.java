package com.mentormarketplace.booking.dto.contract;

import java.time.Instant;

public record SessionJoinWindowData(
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
