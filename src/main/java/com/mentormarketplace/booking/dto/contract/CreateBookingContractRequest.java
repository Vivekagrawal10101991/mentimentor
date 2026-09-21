package com.mentormarketplace.booking.dto.contract;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Create a session booking.
 * Provide either {@code packageId} (classic single-session path) or
 * {@code purchasedLearningPackageId} (redeem one class from a paid package).
 */
public record CreateBookingContractRequest(
        @NotNull UUID mentorId,
        UUID packageId,
        UUID purchasedLearningPackageId,
        @NotBlank String bookingType,
        Instant scheduledStartTime,
        @NotBlank String sessionMode,
        @Size(max = 500) String notes
) {
}
