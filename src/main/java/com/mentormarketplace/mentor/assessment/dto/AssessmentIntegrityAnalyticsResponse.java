package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import java.util.List;

public record AssessmentIntegrityAnalyticsResponse(
        AssessmentType assessmentTypeFilter,
        long totalAttempts,
        double averageWarningCount,
        double averageWarningCountByAttemptSlot1,
        double averageWarningCountByAttemptSlot2,
        long zeroWarningAttempts,
        long oneToTwoWarningAttempts,
        long threeOrMoreWarningAttempts,
        double percentZeroWarnings,
        double percentOneToTwoWarnings,
        double percentThreeOrMoreWarnings,
        List<WarningCountBucket> warningDistribution
) {
    public record WarningCountBucket(int warningCount, long attemptCount) {
    }
}
