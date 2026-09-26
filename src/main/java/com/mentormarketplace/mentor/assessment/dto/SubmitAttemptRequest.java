package com.mentormarketplace.mentor.assessment.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Client-calculated score/rating using the existing quiz grading formula.
 * Attempt lifecycle (ACTIVE, expiry, ownership) is enforced server-side.
 */
public record SubmitAttemptRequest(
        @NotNull
        @DecimalMin("0")
        @DecimalMax("100")
        BigDecimal score,

        @NotNull
        @DecimalMin("0")
        @DecimalMax("5")
        BigDecimal rating,

        /** Optional final answers JSON for audit/recovery. */
        String answersJson
) {
}
