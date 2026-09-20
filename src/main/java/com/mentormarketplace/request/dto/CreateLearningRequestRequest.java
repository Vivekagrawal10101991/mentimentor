package com.mentormarketplace.request.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateLearningRequestRequest(
        @NotBlank String category,
        @NotBlank String subcategory,
        @NotBlank @Pattern(regexp = "^(online|offline)$") String mode,
        @NotBlank @Pattern(regexp = "^(now|later)$") String scheduleType,
        @Size(max = 512) String preferredSchedule,
        @Size(max = 512) String locationPreference,
        /** AT_MENTOR or INVITE_MENTOR when mode is offline. */
        String offlineVenueType,
        /** academic | non-academic — optional; inferred when absent. */
        @Size(max = 32) String requestTrack,
        List<@Size(max = 64) String> goals,
        @Size(max = 64) String currentLevel,
        List<@Size(max = 64) String> learningPreferences,
        List<@Size(max = 128) String> additionalSkills,
        @Size(max = 512) String otherDescription
) {
    public CreateLearningRequestRequest {
        if (offlineVenueType != null && offlineVenueType.isBlank()) {
            offlineVenueType = null;
        }
        if (requestTrack != null && requestTrack.isBlank()) {
            requestTrack = null;
        }
        if (currentLevel != null && currentLevel.isBlank()) {
            currentLevel = null;
        }
        if (otherDescription != null && otherDescription.isBlank()) {
            otherDescription = null;
        }
    }
}
