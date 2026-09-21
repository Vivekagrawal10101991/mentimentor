package com.mentormarketplace.booking.dto.contract;

import java.time.Instant;
import java.util.UUID;

public record JoinSessionData(
        UUID bookingId,
        String status,
        boolean canJoin,
        String joinBlockedReason,
        String meetingUrl,
        Instant joinedAt,
        Instant serverNow
) {
}
