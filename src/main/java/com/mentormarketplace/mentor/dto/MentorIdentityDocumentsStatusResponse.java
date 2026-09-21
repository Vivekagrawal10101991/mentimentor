package com.mentormarketplace.mentor.dto;

public record MentorIdentityDocumentsStatusResponse(
        MentorIdentityDocumentResponse pan,
        MentorIdentityDocumentResponse aadhaar
) {
}
