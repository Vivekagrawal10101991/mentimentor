package com.mentormarketplace.mentor.dto;

import java.time.Instant;
import java.util.UUID;

public record MentorWorkItemResponse(
        UUID id,
        String mediaKind,
        String contentType,
        String originalFilename,
        long sizeBytes,
        String caption,
        int displayOrder,
        Instant createdAt,
        String contentPath
) {
}
