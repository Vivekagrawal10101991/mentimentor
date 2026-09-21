package com.mentormarketplace.booking.dto.contract;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record RescheduleBookingRequest(
        @NotNull Instant scheduledStartTime
) {
}
