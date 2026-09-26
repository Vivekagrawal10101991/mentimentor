package com.mentormarketplace.user.dto.contract;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateUserProfileRequest(
        @Size(min = 1, max = 64) String firstName,
        @Size(min = 1, max = 64) String lastName,
        Integer age,
        /** 12-digit Aadhaar number for adults; submitted for admin review (minors use parent flow). */
        @Pattern(regexp = "^[0-9]{12}$", message = "Aadhaar must be exactly 12 digits") String aadharReference,
        String avatarUrl,
        String timezone,
        String preferredLearningMode,
        String preferredSchedule,
        /** E.164 prefix (e.g. +91). Required together with {@link #phoneNumber} when updating phone. */
        @Pattern(regexp = "^\\+[1-9][0-9]{0,3}$", message = "countryCode must be in +<1-3 digits> format")
        String countryCode,
        /** National digits only (6–15). Required together with {@link #countryCode} when updating phone. */
        @Pattern(regexp = "^[0-9]{6,15}$", message = "phoneNumber must be 6-15 digits")
        String phoneNumber,
        @Size(min = 1) List<@Size(min = 2, max = 32) String> languages,
        LocationInput location
) {
}
