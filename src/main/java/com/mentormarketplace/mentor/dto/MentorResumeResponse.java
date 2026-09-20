package com.mentormarketplace.mentor.dto;

import java.time.Instant;
import java.util.UUID;

public record MentorResumeResponse(
        UUID mentorId,
        boolean hasResume,
        String contentType,
        long sizeBytes,
        String originalFilename,
        Instant uploadedAt,
        String contentPath
) {
    public static MentorResumeResponse empty(UUID mentorId) {
        return new MentorResumeResponse(mentorId, false, null, 0L, null, null, null);
    }
}
