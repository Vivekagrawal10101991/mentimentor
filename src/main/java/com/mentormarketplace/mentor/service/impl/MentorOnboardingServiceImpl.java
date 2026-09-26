package com.mentormarketplace.mentor.service.impl;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.mentor.MentorTrack;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import com.mentormarketplace.mentor.dto.onboarding.MentorOnboardingSaveRequest;
import com.mentormarketplace.mentor.dto.onboarding.MentorOnboardingStatusResponse;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import com.mentormarketplace.mentor.model.MentorTestStatus;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.mentor.repository.MentorWorkItemRepository;
import com.mentormarketplace.mentor.service.MentorOnboardingService;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import com.mentormarketplace.user.support.UserPhoneNumbers;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MentorOnboardingServiceImpl implements MentorOnboardingService {

    private final MentorRepository mentorRepository;
    private final UserRepository userRepository;
    private final MentorWorkItemRepository workItemRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;

    public MentorOnboardingServiceImpl(
            MentorRepository mentorRepository,
            UserRepository userRepository,
            MentorWorkItemRepository workItemRepository,
            AssessmentAttemptRepository assessmentAttemptRepository
    ) {
        this.mentorRepository = mentorRepository;
        this.userRepository = userRepository;
        this.workItemRepository = workItemRepository;
        this.assessmentAttemptRepository = assessmentAttemptRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public MentorOnboardingStatusResponse getStatus(UUID userId) {
        Mentor mentor = mentorRepository.findByUserIdWithExpertise(userId).orElse(null);
        if (mentor == null) {
            User user = userRepository.findById(userId).orElse(null);
            return emptyStatus(user);
        }
        return toStatus(mentor);
    }

    @Override
    @Transactional
    public MentorOnboardingStatusResponse saveProgress(UUID userId, MentorOnboardingSaveRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("User not found"));

        Mentor mentor = mentorRepository.findByUserIdWithExpertise(userId).orElseGet(() -> {
            Mentor m = new Mentor();
            m.setUser(user);
            m.setHourlyRate(BigDecimal.valueOf(500));
            m.setLanguages(new ArrayList<>(List.of("en")));
            m.setExpertise(new ArrayList<>());
            m.setModalities(new ArrayList<>(List.of("video")));
            m.setBio("MentiMentor profile is being built. Details will appear after onboarding.");
            m.setRating(BigDecimal.ZERO);
            return m;
        });

        if (request.firstName() != null && !request.firstName().isBlank()) {
            user.setFirstName(request.firstName().trim());
        }
        if (request.lastName() != null && !request.lastName().isBlank()) {
            user.setLastName(request.lastName().trim());
        }
        if (request.phoneNumber() != null || request.countryCode() != null) {
            if (request.phoneNumber() == null || request.countryCode() == null) {
                throw new BadRequestException("countryCode and phoneNumber are required together");
            }
            UserPhoneNumbers.apply(user, request.countryCode(), request.phoneNumber(), userRepository);
        } else if (request.step() != null && request.step() == 1
                && !UserPhoneNumbers.isRealPhone(user.getCountryCode())) {
            throw new BadRequestException("Mobile number is required");
        }

        if (request.gender() != null) {
            mentor.setGender(request.gender());
        }
        if (request.city() != null && !request.city().isBlank()) {
            mentor.setCity(request.city().trim());
            user.setLocationCity(request.city().trim());
        }
        if (request.teachingMode() != null && !request.teachingMode().isBlank()) {
            mentor.setTeachingMode(request.teachingMode().trim().toUpperCase());
            mentor.setModalities(modalitiesFromTeachingMode(mentor.getTeachingMode()));
        }

        if (request.expertiseCategories() != null && !request.expertiseCategories().isEmpty()) {
            List<String> subs = request.expertiseSubcategories() == null
                    ? List.of()
                    : request.expertiseSubcategories();
            List<MentorExpertise> expertise = new ArrayList<>();
            for (int i = 0; i < request.expertiseCategories().size(); i++) {
                String cat = request.expertiseCategories().get(i);
                String sub = i < subs.size() ? subs.get(i) : "General";
                expertise.add(new MentorExpertise(cat, sub));
            }
            if (expertise.isEmpty()) {
                throw new BadRequestException("At least one expertise is required");
            }
            boolean expertiseChanged = !sameExpertise(mentor.getExpertise(), expertise);
            mentor.setExpertise(expertise);
            // Adding/changing subjects after completion requires finishing pending assessments.
            if (expertiseChanged && "COMPLETED".equalsIgnoreCase(mentor.getOnboardingStatus())) {
                mentor.setOnboardingStatus("IN_PROGRESS");
            }
        }

        if (request.languages() != null && !request.languages().isEmpty()) {
            mentor.setLanguages(new ArrayList<>(request.languages()));
        }

        if (request.highestQualification() != null) {
            mentor.setHighestQualification(request.highestQualification());
        }
        if (request.college() != null) {
            mentor.setCollege(request.college());
        }
        if (request.degree() != null) {
            mentor.setDegree(request.degree());
        }
        if (request.specialization() != null) {
            mentor.setSpecialization(request.specialization());
        }
        if (request.yearOfCompletion() != null) {
            mentor.setYearOfCompletion(request.yearOfCompletion());
        }
        if (request.marksOrCgpa() != null) {
            mentor.setMarksOrCgpa(request.marksOrCgpa());
        }
        if (request.professionalExperienceYears() != null) {
            mentor.setProfessionalExperienceYears(request.professionalExperienceYears());
        }
        if (request.teachingExperienceYears() != null) {
            mentor.setTeachingExperienceYears(request.teachingExperienceYears());
        }
        if (request.ageGroupsTaught() != null) {
            mentor.setAgeGroupsTaught(request.ageGroupsTaught());
        }
        if (request.experienceDetails() != null) {
            mentor.setExperienceDetails(request.experienceDetails().isBlank() ? null : request.experienceDetails().trim());
        }

        // Academic-only assessment scores — ignore silently for non-academic mentors.
        // First-time scores must come from a SUBMITTED assessment attempt (or already exist
        // for mentors who completed assessments before attempt tracking).
        boolean nonAcademic = MentorTrack.isNonAcademicOnly(mentor);
        if (!nonAcademic) {
            if (canPersistAssessmentScore(mentor, AssessmentType.KNOWLEDGE, mentor.getKnowledgeRating())) {
                if (request.knowledgeScore() != null) {
                    mentor.setKnowledgeScore(request.knowledgeScore());
                    mentor.setTestStatus(MentorTestStatus.COMPLETED);
                }
                if (request.knowledgeRating() != null) {
                    mentor.setKnowledgeRating(scale2(request.knowledgeRating()));
                }
            }
            if (canPersistAssessmentScore(mentor, AssessmentType.PEDAGOGY, mentor.getPedagogyRating())) {
                if (request.pedagogyScore() != null) {
                    mentor.setPedagogyScore(request.pedagogyScore());
                }
                if (request.pedagogyRating() != null) {
                    mentor.setPedagogyRating(scale2(request.pedagogyRating()));
                }
            }
        }

        if (request.panNumber() != null && !request.panNumber().isBlank()) {
            String pan = request.panNumber().replaceAll("\\s+", "").toUpperCase();
            if (!pan.matches("^[A-Z]{5}[0-9]{4}[A-Z]$")) {
                throw new BadRequestException("Enter a valid 10-character PAN (e.g. ABCDE1234F)");
            }
            mentor.setPanNumber(pan);
            mentor.setPanLast4(pan.substring(pan.length() - 4));
        }
        if (request.aadhaarNumber() != null && !request.aadhaarNumber().isBlank()) {
            String aadhaar = request.aadhaarNumber().replaceAll("\\s+", "");
            if (!aadhaar.matches("^[0-9]{12}$")) {
                throw new BadRequestException("Enter a valid 12-digit Aadhaar number");
            }
            mentor.setAadhaarNumber(aadhaar);
            mentor.setAadhaarLast4(aadhaar.substring(aadhaar.length() - 4));
        }
        if (mentor.getPanLast4() != null && mentor.getAadhaarLast4() != null
                && hasIdentityDocuments(mentor)) {
            mentor.setVerificationStatus("UNDER_REVIEW");
        }

        if (request.step() != null) {
            mentor.setOnboardingStep(Math.max(mentor.getOnboardingStep(), request.step()));
            if (!"COMPLETED".equalsIgnoreCase(mentor.getOnboardingStatus())) {
                mentor.setOnboardingStatus("IN_PROGRESS");
            }
        }

        boolean complete = Boolean.TRUE.equals(request.completeOnboarding());
        if (complete) {
            if ("COMPLETED".equalsIgnoreCase(mentor.getOnboardingStatus())
                    && "UNDER_REVIEW".equalsIgnoreCase(mentor.getVerificationStatus())) {
                // Idempotent resubmit — return current status without re-finalizing.
            } else {
                finalizeOnboarding(mentor);
            }
        } else {
            mentor.setProfileCompletenessPercent(computeCompleteness(mentor));
        }

        userRepository.save(user);
        Mentor saved = mentorRepository.save(mentor);
        return toStatus(saved);
    }

    private void finalizeOnboarding(Mentor mentor) {
        if (mentor.getExpertise() == null || mentor.getExpertise().isEmpty()) {
            throw new BadRequestException("Complete expertise before finishing onboarding");
        }
        if (mentor.getPanLast4() == null || mentor.getAadhaarLast4() == null) {
            throw new BadRequestException("Complete identity verification before finishing");
        }
        if (!hasIdentityDocuments(mentor)) {
            throw new BadRequestException("Upload PAN and Aadhaar documents before finishing");
        }

        boolean nonAcademic = MentorTrack.isNonAcademicOnly(mentor);

        if (nonAcademic) {
            finalizeNonAcademic(mentor);
            return;
        }

        // Academic: knowledge/pedagogy may be deferred — profile stays IN_PROGRESS until done.
        boolean assessmentsComplete =
                mentor.getKnowledgeRating() != null && mentor.getPedagogyRating() != null;

        BigDecimal recommended = computeRecommendedRate(mentor);
        mentor.setRecommendedHourlyRate(recommended);
        mentor.setHourlyRate(recommended);
        mentor.setRating(computeMentimentorRating(mentor));
        mentor.setVerificationStatus("UNDER_REVIEW");
        mentor.setOnboardingStep(7);
        mentor.setProfileCompletenessPercent(computeCompleteness(mentor));

        if (assessmentsComplete) {
            mentor.setOnboardingStatus("COMPLETED");
            mentor.setTestStatus(MentorTestStatus.COMPLETED);
            mentor.setProfileCompletenessPercent(100);
            if (mentor.getBio() == null || mentor.getBio().contains("being built")) {
                String domain = mentor.getExpertise().isEmpty()
                        ? "learning"
                        : mentor.getExpertise().getFirst().getCategory();
                mentor.setBio("Verified MentiMentor for " + domain
                        + ". Capability-assessed and matched based on learner needs.");
            }
            if (mentor.getHeadline() == null || mentor.getHeadline().isBlank()) {
                mentor.setHeadline("Capability-verified mentor");
            }
        } else {
            mentor.setOnboardingStatus("IN_PROGRESS");
            if (mentor.getTestStatus() == null || mentor.getTestStatus() == MentorTestStatus.NONE) {
                mentor.setTestStatus(MentorTestStatus.PENDING);
            }
        }
    }

    private void finalizeNonAcademic(Mentor mentor) {
        boolean hasIntro = mentor.getIntroVideoStorageKey() != null
                && !mentor.getIntroVideoStorageKey().isBlank();
        if (!hasIntro) {
            throw new BadRequestException("Upload an introduction video before submitting for verification");
        }
        long workCount = workItemRepository.countByMentorId(mentor.getId());
        if (workCount < 1) {
            throw new BadRequestException("Add at least one work sample before submitting for verification");
        }

        BigDecimal recommended = computeNonAcademicRecommendedRate(mentor);
        mentor.setRecommendedHourlyRate(recommended);
        mentor.setHourlyRate(recommended);
        mentor.setRating(computeNonAcademicRating(mentor));
        mentor.setVerificationStatus("UNDER_REVIEW");
        mentor.setOnboardingStatus("COMPLETED");
        mentor.setTestStatus(MentorTestStatus.NONE);
        mentor.setOnboardingStep(4);
        mentor.setProfileCompletenessPercent(100);

        if (mentor.getBio() == null || mentor.getBio().contains("being built")) {
            String domain = mentor.getExpertise().isEmpty()
                    ? "skills"
                    : mentor.getExpertise().getFirst().getCategory();
            mentor.setBio("Skill mentor for " + domain
                    + ". Profile reviewed from introduction video and work samples.");
        }
        if (mentor.getHeadline() == null || mentor.getHeadline().isBlank()) {
            mentor.setHeadline("Skill mentor · under review");
        }
    }

    private static boolean sameExpertise(List<MentorExpertise> current, List<MentorExpertise> next) {
        if (current == null || current.isEmpty()) {
            return next == null || next.isEmpty();
        }
        if (next == null || current.size() != next.size()) {
            return false;
        }
        for (int i = 0; i < current.size(); i++) {
            MentorExpertise a = current.get(i);
            MentorExpertise b = next.get(i);
            if (a == null || b == null) {
                return false;
            }
            if (!java.util.Objects.equals(a.getCategory(), b.getCategory())
                    || !java.util.Objects.equals(a.getSubcategory(), b.getSubcategory())) {
                return false;
            }
        }
        return true;
    }

    static BigDecimal computeRecommendedRate(Mentor mentor) {
        double base = 450;
        double knowledge = mentor.getKnowledgeRating() == null ? 0 : mentor.getKnowledgeRating().doubleValue();
        double pedagogy = mentor.getPedagogyRating() == null ? 0 : mentor.getPedagogyRating().doubleValue();
        int teachYears = mentor.getTeachingExperienceYears() == null ? 0 : mentor.getTeachingExperienceYears();
        int proYears = mentor.getProfessionalExperienceYears() == null ? 0 : mentor.getProfessionalExperienceYears();

        double rate = base
                + knowledge * 70
                + pedagogy * 60
                + Math.min(teachYears, 15) * 18
                + Math.min(proYears, 15) * 8
                + qualificationBonus(mentor.getHighestQualification());

        if (mentor.getPanLast4() != null && mentor.getAadhaarLast4() != null) {
            rate += 40;
        }
        return BigDecimal.valueOf(Math.round(rate / 10.0) * 10L).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal computeNonAcademicRecommendedRate(Mentor mentor) {
        double base = 400;
        int proYears = mentor.getProfessionalExperienceYears() == null ? 0 : mentor.getProfessionalExperienceYears();
        int teachYears = mentor.getTeachingExperienceYears() == null ? 0 : mentor.getTeachingExperienceYears();
        double rate = base
                + Math.min(proYears, 15) * 20
                + Math.min(teachYears, 15) * 12
                + 40; // verification submitted
        if (mentor.getResumeStorageKey() != null && !mentor.getResumeStorageKey().isBlank()) {
            rate += 20;
        }
        return BigDecimal.valueOf(Math.round(rate / 10.0) * 10L).setScale(2, RoundingMode.HALF_UP);
    }

    private static double qualificationBonus(String qualification) {
        if (qualification == null || qualification.isBlank()) {
            return 0;
        }
        String q = qualification.toLowerCase();
        if (q.contains("phd") || q.contains("doctor")) {
            return 120;
        }
        if (q.contains("master") || q.contains("m.tech") || q.contains("m.sc") || q.contains("mba")) {
            return 80;
        }
        if (q.contains("bachelor") || q.contains("b.tech") || q.contains("b.sc") || q.contains("b.e")) {
            return 40;
        }
        return 20;
    }

    BigDecimal computeMentimentorRating(Mentor mentor) {
        double knowledge = mentor.getKnowledgeRating() == null ? 0 : mentor.getKnowledgeRating().doubleValue();
        double pedagogy = mentor.getPedagogyRating() == null ? 0 : mentor.getPedagogyRating().doubleValue();
        double experience = Math.min(
                5.0,
                ((mentor.getTeachingExperienceYears() == null ? 0 : mentor.getTeachingExperienceYears()) * 0.25)
                        + ((mentor.getProfessionalExperienceYears() == null ? 0 : mentor.getProfessionalExperienceYears()) * 0.1)
        );
        double profile = computeCompleteness(mentor) / 20.0;
        double rating = (knowledge * 0.35) + (pedagogy * 0.35) + (experience * 0.15) + (Math.min(profile, 5) * 0.15);
        return BigDecimal.valueOf(rating).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal computeNonAcademicRating(Mentor mentor) {
        double experience = Math.min(
                5.0,
                ((mentor.getProfessionalExperienceYears() == null ? 0 : mentor.getProfessionalExperienceYears()) * 0.2)
                        + ((mentor.getTeachingExperienceYears() == null ? 0 : mentor.getTeachingExperienceYears()) * 0.15)
                        + 2.5
        );
        return BigDecimal.valueOf(experience).setScale(2, RoundingMode.HALF_UP);
    }

    private int computeCompleteness(Mentor mentor) {
        boolean nonAcademic = MentorTrack.isNonAcademicOnly(mentor);
        int score = 0;
        if (mentor.getCity() != null && !mentor.getCity().isBlank()) score += 10;
        if (mentor.getTeachingMode() != null) score += 10;
        if (mentor.getExpertise() != null && !mentor.getExpertise().isEmpty()) score += 15;
        if (mentor.getPanLast4() != null) score += 5;
        if (mentor.getAadhaarLast4() != null) score += 5;

        if (nonAcademic) {
            if (mentor.getIntroVideoStorageKey() != null && !mentor.getIntroVideoStorageKey().isBlank()) {
                score += 25;
            }
            if (mentor.getId() != null && workItemRepository.countByMentorId(mentor.getId()) > 0) {
                score += 20;
            }
            if (mentor.getResumeStorageKey() != null && !mentor.getResumeStorageKey().isBlank()) {
                score += 5;
            }
            if (mentor.getExperienceDetails() != null && !mentor.getExperienceDetails().isBlank()) {
                score += 5;
            }
        } else {
            if (mentor.getHighestQualification() != null) score += 10;
            if (mentor.getCollege() != null) score += 5;
            if (mentor.getTeachingExperienceYears() != null) score += 10;
            if (mentor.getKnowledgeRating() != null) score += 15;
            if (mentor.getPedagogyRating() != null) score += 15;
        }
        return Math.min(100, score);
    }

    private static List<String> modalitiesFromTeachingMode(String mode) {
        if ("OFFLINE".equalsIgnoreCase(mode)) {
            return new ArrayList<>(List.of("in_person"));
        }
        if ("BOTH".equalsIgnoreCase(mode)) {
            return new ArrayList<>(List.of("video", "in_person"));
        }
        return new ArrayList<>(List.of("video"));
    }

    private boolean canPersistAssessmentScore(
            Mentor mentor,
            AssessmentType type,
            BigDecimal existingRating
    ) {
        if (existingRating != null) {
            return true;
        }
        if (mentor.getId() == null) {
            return false;
        }
        return assessmentAttemptRepository.existsByMentorIdAndAssessmentTypeAndStatus(
                mentor.getId(),
                type,
                AssessmentAttemptStatus.SUBMITTED
        );
    }

    private static BigDecimal scale2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static MentorOnboardingStatusResponse emptyStatus(User user) {
        String phoneCc = user == null ? null : user.getCountryCode();
        String phoneNational = user == null ? null : user.getPhoneNumber();
        if (!UserPhoneNumbers.isRealPhone(phoneCc)) {
            phoneCc = null;
            phoneNational = null;
        }
        return new MentorOnboardingStatusResponse(
                null,
                0,
                "NOT_STARTED",
                0,
                "PENDING",
                null,
                null,
                null,
                null,
                null,
                null,
                user == null ? null : user.getFirstName(),
                user == null ? null : user.getLastName(),
                phoneCc,
                phoneNational,
                null,
                user == null ? null : user.getLocationCity(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                List.of(),
                false,
                false,
                false,
                false,
                false,
                0,
                false,
                false,
                false,
                false
        );
    }

    private MentorOnboardingStatusResponse toStatus(Mentor mentor) {
        List<String> cats = mentor.getExpertise() == null
                ? List.of()
                : mentor.getExpertise().stream().map(MentorExpertise::getCategory).toList();
        List<String> subs = mentor.getExpertise() == null
                ? List.of()
                : mentor.getExpertise().stream().map(MentorExpertise::getSubcategory).toList();

        boolean nonAcademic = MentorTrack.isNonAcademicOnly(mentor);
        boolean hasIntro = mentor.getIntroVideoStorageKey() != null
                && !mentor.getIntroVideoStorageKey().isBlank();
        boolean hasResume = mentor.getResumeStorageKey() != null
                && !mentor.getResumeStorageKey().isBlank();
        boolean hasPanDoc = mentor.getPanDocumentStorageKey() != null
                && !mentor.getPanDocumentStorageKey().isBlank();
        boolean hasAadhaarDoc = mentor.getAadhaarDocumentStorageKey() != null
                && !mentor.getAadhaarDocumentStorageKey().isBlank();
        int workCount = mentor.getId() == null ? 0 : (int) workItemRepository.countByMentorId(mentor.getId());
        boolean evidenceComplete = hasIntro && workCount > 0;

        BigDecimal rating = mentor.getRating() == null || mentor.getRating().compareTo(BigDecimal.ZERO) == 0
                ? (nonAcademic
                        ? (evidenceComplete ? computeNonAcademicRating(mentor) : null)
                        : (mentor.getKnowledgeRating() != null && mentor.getPedagogyRating() != null
                                ? computeMentimentorRating(mentor)
                                : null))
                : mentor.getRating();

        List<String> breakdown = nonAcademic
                ? List.of(
                        "Introduction video",
                        "Work samples",
                        "Optional resume",
                        "Verification",
                        "Student Feedback (as you teach)"
                )
                : List.of(
                        "Qualification",
                        "Experience",
                        "Knowledge Assessment",
                        "Pedagogy Assessment",
                        "Verification",
                        "Student Feedback (as you teach)"
                );

        User user = mentor.getUser();
        String phoneCc = user == null ? null : user.getCountryCode();
        String phoneNational = user == null ? null : user.getPhoneNumber();
        if (!UserPhoneNumbers.isRealPhone(phoneCc)) {
            phoneCc = null;
            phoneNational = null;
        }
        return new MentorOnboardingStatusResponse(
                mentor.getId(),
                mentor.getOnboardingStep(),
                mentor.getOnboardingStatus(),
                mentor.getProfileCompletenessPercent(),
                mentor.getVerificationStatus(),
                mentor.getKnowledgeScore(),
                mentor.getKnowledgeRating(),
                mentor.getPedagogyScore(),
                mentor.getPedagogyRating(),
                mentor.getRecommendedHourlyRate() != null
                        ? mentor.getRecommendedHourlyRate()
                        : mentor.getHourlyRate(),
                rating,
                user == null ? null : user.getFirstName(),
                user == null ? null : user.getLastName(),
                phoneCc,
                phoneNational,
                mentor.getGender(),
                mentor.getCity(),
                mentor.getTeachingMode(),
                mentor.getHighestQualification(),
                mentor.getCollege(),
                mentor.getDegree(),
                mentor.getMarksOrCgpa(),
                mentor.getYearOfCompletion(),
                mentor.getTeachingExperienceYears(),
                mentor.getProfessionalExperienceYears(),
                mentor.getExperienceDetails(),
                cats,
                subs,
                breakdown,
                !nonAcademic && mentor.getKnowledgeRating() != null,
                !nonAcademic && mentor.getPedagogyRating() != null,
                mentor.getPanLast4() != null && mentor.getAadhaarLast4() != null
                        && hasPanDoc && hasAadhaarDoc,
                hasIntro,
                hasResume,
                workCount,
                nonAcademic,
                evidenceComplete,
                hasPanDoc,
                hasAadhaarDoc
        );
    }

    private static boolean hasIdentityDocuments(Mentor mentor) {
        return mentor.getPanDocumentStorageKey() != null
                && !mentor.getPanDocumentStorageKey().isBlank()
                && mentor.getAadhaarDocumentStorageKey() != null
                && !mentor.getAadhaarDocumentStorageKey().isBlank();
    }
}
