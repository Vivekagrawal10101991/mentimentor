package com.mentormarketplace.mentor.dto.onboarding;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/** Progressive mentor onboarding payload — fields are optional per step. */
public record MentorOnboardingSaveRequest(
        @Min(1) @Max(7) Integer step,
        @Size(max = 128) String firstName,
        @Size(max = 128) String lastName,
        /** E.164 prefix (e.g. +91). Required with {@link #phoneNumber} on basic-info step. */
        @Pattern(regexp = "^\\+[1-9][0-9]{0,3}$", message = "countryCode must be in +<1-3 digits> format")
        String countryCode,
        /** National digits only (6–15). Required with {@link #countryCode} on basic-info step. */
        @Pattern(regexp = "^[0-9]{6,15}$", message = "phoneNumber must be 6-15 digits")
        String phoneNumber,
        @Size(max = 32) String gender,
        @Size(max = 128) String city,
        /** ONLINE | OFFLINE | BOTH */
        @Size(max = 16) String teachingMode,
        List<@NotBlank String> expertiseCategories,
        List<@NotBlank String> expertiseSubcategories,
        List<@NotBlank String> languages,
        @Size(max = 128) String highestQualification,
        @Size(max = 256) String college,
        @Size(max = 128) String degree,
        @Size(max = 128) String specialization,
        Integer yearOfCompletion,
        @Size(max = 32) String marksOrCgpa,
        Integer professionalExperienceYears,
        Integer teachingExperienceYears,
        @Size(max = 256) String ageGroupsTaught,
        @Size(max = 4000) String experienceDetails,
        @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal knowledgeScore,
        @DecimalMin("0.0") @DecimalMax("5.0") BigDecimal knowledgeRating,
        @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal pedagogyScore,
        @DecimalMin("0.0") @DecimalMax("5.0") BigDecimal pedagogyRating,
        @Size(min = 4, max = 20) String panNumber,
        @Size(min = 4, max = 20) String aadhaarNumber,
        Boolean completeOnboarding
) {
}
