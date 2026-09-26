package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentTerminationReason;
import jakarta.validation.constraints.NotNull;

public record TerminateAttemptRequest(
        @NotNull AssessmentTerminationReason reason
) {
}
