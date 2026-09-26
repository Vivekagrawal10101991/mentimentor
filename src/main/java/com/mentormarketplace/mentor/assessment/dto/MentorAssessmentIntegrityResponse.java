package com.mentormarketplace.mentor.assessment.dto;

import java.util.UUID;

public record MentorAssessmentIntegrityResponse(
        UUID mentorId,
        AssessmentTypeIntegritySummaryDto knowledge,
        AssessmentTypeIntegritySummaryDto pedagogy
) {
}
