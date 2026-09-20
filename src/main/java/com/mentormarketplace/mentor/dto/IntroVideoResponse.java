package com.mentormarketplace.mentor.dto;

import java.time.Instant;
import java.util.UUID;

public record IntroVideoResponse(
        UUID mentorId,
        boolean hasIntroVideo,
        String contentType,
        long sizeBytes,
        Instant uploadedAt,
        /** Relative API path for authenticated playback (owner). */
        String playbackPath
) {
    public static IntroVideoResponse empty(UUID mentorId) {
        return new IntroVideoResponse(mentorId, false, null, 0L, null, null);
    }
}
