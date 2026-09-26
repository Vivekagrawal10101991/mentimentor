package com.mentormarketplace.mentor.dto.onboarding;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record MentorOnboardingStatusResponse(
        UUID mentorId,
        int onboardingStep,
        String onboardingStatus,
        int profileCompletenessPercent,
        String verificationStatus,
        BigDecimal knowledgeScore,
        BigDecimal knowledgeRating,
        BigDecimal pedagogyScore,
        BigDecimal pedagogyRating,
        BigDecimal recommendedHourlyRate,
        BigDecimal mentimentorRating,
        String firstName,
        String lastName,
        String countryCode,
        String phoneNumber,
        String gender,
        String city,
        String teachingMode,
        String highestQualification,
        String college,
        String degree,
        String marksOrCgpa,
        Integer yearOfCompletion,
        Integer teachingExperienceYears,
        Integer professionalExperienceYears,
        String experienceDetails,
        List<String> expertiseCategories,
        List<String> expertiseSubcategories,
        List<String> rateBreakdown,
        boolean knowledgeAssessmentComplete,
        boolean pedagogyAssessmentComplete,
        boolean identityVerificationComplete,
        boolean hasIntroVideo,
        boolean hasResume,
        int workItemCount,
        boolean nonAcademicTrack,
        boolean evidenceComplete,
        boolean hasPanDocument,
        boolean hasAadhaarDocument
) {
}
