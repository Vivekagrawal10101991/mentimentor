package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import java.math.BigDecimal;
import java.util.List;

public record AssessmentTypeIntegritySummaryDto(
        AssessmentType assessmentType,
        String displayName,
        BigDecimal latestScore,
        BigDecimal bestScore,
        int attemptsUsed,
        int totalWarnings,
        double warningsPerAttempt,
        AssessmentAttemptStatus latestAttemptStatus,
        List<AssessmentAttemptIntegrityAdminDto> attempts
) {
}
