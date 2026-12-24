package com.mentormarketplace.mentor.service;

import com.mentormarketplace.mentor.dto.CreateMentorProfileRequest;
import com.mentormarketplace.mentor.dto.MentorProfileResponse;
import com.mentormarketplace.mentor.dto.MentorSearchResponse;
import com.mentormarketplace.mentor.dto.contract.MentorDetailEnvelope;
import com.mentormarketplace.mentor.dto.contract.MentorProfileEnvelope;
import com.mentormarketplace.mentor.availability.dto.MentorAvailabilityRequest;
import com.mentormarketplace.mentor.availability.dto.MentorAvailabilityResponse;
import java.util.List;
import java.util.UUID;

public interface MentorService {

    MentorProfileResponse createOrUpdateProfile(CreateMentorProfileRequest request);

    MentorDetailEnvelope getMentorById(UUID id);

    MentorAvailabilityResponse updateAvailability(MentorAvailabilityRequest request, UUID callerUserId);

    List<MentorAvailabilityResponse> getAvailableMentors();

    void syncAvailabilityToDb();

    /**
     * Hard filters: learning {@code matchMode} + subject {@code category} (+ offline PIN when present).
     * {@code subcategory} and {@code academicLevel} are ranking signals, not eligibility filters.
     *
     * @param matchMode {@code online} / {@code offline} — teaching-mode eligibility
     * @param academicLevel optional grade id (e.g. {@code class-9-10}) for academic ranking
     */
    MentorSearchResponse searchMentors(
            String category,
            String subcategory,
            Double radiusKm,
            String pinCode,
            String matchMode,
            String academicLevel,
            int page,
            int pageSize
    );

    MentorProfileEnvelope getMyMentorProfileContract(UUID userId);
}
