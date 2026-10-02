package com.mentormarketplace.mentor.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record MentorSearchItem(
        UUID mentorId,
        String fullName,
        String headline,
        BigDecimal rating,
        BigDecimal hourlyRate,
        List<ExpertiseRequest> expertise,
        List<String> languages,
        boolean available,
        Double distanceMeters,
        String approximateLocation,
        boolean hasShowcase,
        String matchType,
        String matchReason,
        String teachingMode,
        List<String> supportedAcademicLevels,
        List<String> specializations,
        int totalSessions
) {
    /** Backward-compatible constructor for callers that do not supply relevance fields. */
    public MentorSearchItem(
            UUID mentorId,
            String fullName,
            String headline,
            BigDecimal rating,
            BigDecimal hourlyRate,
            List<ExpertiseRequest> expertise,
            List<String> languages,
            boolean available,
            Double distanceMeters,
            String approximateLocation,
            boolean hasShowcase
    ) {
        this(
                mentorId,
                fullName,
                headline,
                rating,
                hourlyRate,
                expertise,
                languages,
                available,
                distanceMeters,
                approximateLocation,
                hasShowcase,
                null,
                null,
                null,
                List.of(),
                List.of(),
                0
        );
    }
}
