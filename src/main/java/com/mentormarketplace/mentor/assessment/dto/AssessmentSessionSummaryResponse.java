package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentType;

public record AssessmentSessionSummaryResponse(
        AssessmentType assessmentType,
        int maxAttempts,
        int attemptsUsed,
        int attemptsRemaining,
        boolean canStart,
        AssessmentAttemptResponse activeAttempt,
        AssessmentAttemptResponse latestAttempt,
        String displayName,
        int durationMinutes
) {
    public static AssessmentSessionSummaryResponse empty(
            AssessmentType type,
            int maxAttempts,
            int durationMinutes,
            String displayName
    ) {
        return new AssessmentSessionSummaryResponse(
                type,
                maxAttempts,
                0,
                maxAttempts,
                true,
                null,
                null,
                displayName,
                durationMinutes
        );
    }
}
