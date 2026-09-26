package com.mentormarketplace.mentor.assessment.dto;

import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEventType;
import java.time.Instant;
import java.util.UUID;

public record AssessmentIntegrityEventAdminDto(
        UUID id,
        UUID attemptId,
        AssessmentIntegrityEventType eventType,
        Instant occurredAt,
        Long durationMs,
        String metadataJson
) {
}
