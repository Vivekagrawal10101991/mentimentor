package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityReviewFlag;
import com.mentormarketplace.mentor.assessment.model.AssessmentTerminationReason;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Admin-only attempt integrity summary. Not returned on mentor/learner APIs. */
public record AssessmentAttemptIntegrityAdminDto(
        UUID attemptId,
        AssessmentType assessmentType,
        int attemptNumber,
        AssessmentAttemptStatus status,
        BigDecimal score,
        BigDecimal rating,
        Instant startedAt,
        Instant submittedAt,
        Instant terminatedAt,
        AssessmentTerminationReason terminationReason,
        int warningCount,
        int faceNotDetectedCount,
        int headTurnCount,
        int visibilityWarningCount,
        int fullscreenExitCount,
        long totalAttentionWarningDurationMs,
        Instant firstWarningAt,
        Instant lastWarningAt,
        AssessmentIntegrityReviewFlag integrityReviewFlag,
        List<AssessmentIntegrityEventAdminDto> events
) {
}
