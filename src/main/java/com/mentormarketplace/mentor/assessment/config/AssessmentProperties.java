package com.mentormarketplace.mentor.assessment.config;

import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.assessment")
public record AssessmentProperties(
        int maxAttempts,
        int knowledgeDurationMinutes,
        int pedagogyDurationMinutes,
        /**
         * When total attention-related warnings on an attempt reach this value,
         * integrityReviewFlag becomes REVIEW (neutral admin signal only — not pricing).
         */
        int integrityReviewWarningThreshold
) {
    public AssessmentProperties {
        if (maxAttempts <= 0) {
            maxAttempts = 2;
        }
        if (knowledgeDurationMinutes <= 0) {
            knowledgeDurationMinutes = 15;
        }
        if (pedagogyDurationMinutes <= 0) {
            pedagogyDurationMinutes = 20;
        }
        if (integrityReviewWarningThreshold <= 0) {
            integrityReviewWarningThreshold = 5;
        }
    }

    public int durationMinutes(AssessmentType type) {
        return type == AssessmentType.PEDAGOGY ? pedagogyDurationMinutes : knowledgeDurationMinutes;
    }
}
