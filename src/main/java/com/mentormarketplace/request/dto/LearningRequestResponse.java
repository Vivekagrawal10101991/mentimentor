package com.mentormarketplace.request.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LearningRequestResponse(
        UUID id,
        UUID menteeId,
        String category,
        String subcategory,
        String mode,
        String scheduleType,
        String preferredSchedule,
        String locationPreference,
        String offlineVenueType,
        String status,
        String matchingNote,
        Instant confirmationExpiresAt,
        Long confirmationRemainingSeconds,
        String requestTrack,
        List<String> goals,
        String currentLevel,
        List<String> learningPreferences,
        List<String> additionalSkills,
        String otherDescription
) {
}
