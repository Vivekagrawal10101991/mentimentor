package com.mentormarketplace.mentor.assessment.dto;

import jakarta.validation.constraints.NotBlank;

public record SaveAttemptAnswersRequest(
        @NotBlank String answersJson
) {
}
