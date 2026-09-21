package com.mentormarketplace.admin.dto;

import java.util.UUID;

public record MentorKycQueueItem(
        UUID mentorId,
        UUID userId,
        String firstName,
        String lastName,
        String email,
        String phoneCountryCode,
        String phoneNational,
        /** False when the account only has a synthetic Google placeholder phone. */
        boolean hasRealPhone,
        String panNumber,
        String aadhaarNumber,
        String panLast4,
        String aadhaarLast4,
        boolean hasPanDocument,
        boolean hasAadhaarDocument,
        String panDocumentContentType,
        String aadhaarDocumentContentType,
        String panDocumentUrl,
        String aadhaarDocumentUrl,
        String verificationStatus,
        String onboardingStatus
) {
}
