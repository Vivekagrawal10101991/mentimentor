package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEventType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Client-reported integrity metadata only — never includes media payloads.
 */
public record RecordIntegrityEventRequest(
        @NotNull AssessmentIntegrityEventType eventType,
        Instant timestamp,
        @PositiveOrZero Long durationMs,
        @Size(max = 1000) String metadataJson
) {
}
