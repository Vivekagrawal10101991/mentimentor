package com.mentormarketplace.mentor.dto;

import com.mentormarketplace.learningpackage.dto.PublicLearningPackageData;
import java.util.List;
import java.util.UUID;

public record MentorShowcaseResponse(
        UUID mentorId,
        String fullName,
        String headline,
        String bio,
        String experienceDetails,
        List<String> expertiseCategories,
        List<String> expertiseSubcategories,
        boolean hasIntroVideo,
        String introVideoPath,
        List<MentorWorkItemResponse> workItems,
        boolean hasResume,
        String resumeFilename,
        String resumePath,
        String teachingMode,
        String city,
        String verificationStatus,
        List<PublicLearningPackageData> learningPackages
) {
}
