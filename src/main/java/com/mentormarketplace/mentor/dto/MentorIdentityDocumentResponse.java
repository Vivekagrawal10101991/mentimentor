package com.mentormarketplace.mentor.dto;

public record MentorIdentityDocumentResponse(
        String kind,
        boolean uploaded,
        String contentType,
        String originalFilename,
        Long sizeBytes,
        String contentPath
) {
}
