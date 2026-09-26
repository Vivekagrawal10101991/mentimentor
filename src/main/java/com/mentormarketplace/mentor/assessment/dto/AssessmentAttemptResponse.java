package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentTerminationReason;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AssessmentAttemptResponse(
        UUID attemptId,
        AssessmentType assessmentType,
        int attemptNumber,
        int maxAttempts,
        int attemptsRemaining,
        AssessmentAttemptStatus status,
        Instant startedAt,
        Instant expiresAt,
        Instant submittedAt,
        Instant terminatedAt,
        AssessmentTerminationReason terminationReason,
        int durationMinutes,
        Instant quizEnteredAt,
        BigDecimal score,
        BigDecimal rating,
        String answersJson,
        Instant serverNow
) {
}
