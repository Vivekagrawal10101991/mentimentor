package com.mentormarketplace.request.service.impl;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.request.dto.CreateLearningRequestRequest;
import com.mentormarketplace.request.dto.LearningRequestResponse;
import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.request.repository.LearningRequestRepository;
import com.mentormarketplace.request.service.LearningRequestService;
import com.mentormarketplace.notification.LearningRequestNotifier;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.NotificationRelatedEntityType;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.service.NotificationPort;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LearningRequestServiceImpl implements LearningRequestService {
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_AWAITING_CONFIRMATION = "AWAITING_CONFIRMATION";
    private static final String STATUS_ACCEPTED = "ACCEPTED";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final Duration CONFIRMATION_WINDOW = Duration.ofMinutes(5);

    private final UserRepository userRepository;
    private final MentorRepository mentorRepository;
    private final LearningRequestRepository learningRequestRepository;
    private final LearningRequestNotifier learningRequestNotifier;
    private final NotificationPort notificationService;

    public LearningRequestServiceImpl(
            UserRepository userRepository,
            MentorRepository mentorRepository,
            LearningRequestRepository learningRequestRepository,
            LearningRequestNotifier learningRequestNotifier,
            NotificationPort notificationService
    ) {
        this.userRepository = userRepository;
        this.mentorRepository = mentorRepository;
        this.learningRequestRepository = learningRequestRepository;
        this.learningRequestNotifier = learningRequestNotifier;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public LearningRequestResponse create(UUID userId, CreateLearningRequestRequest request) {
        User user = userRepository.findById(userId).orElseThrow(() -> new BadRequestException("User not found"));
        if ("offline".equalsIgnoreCase(request.mode())) {
            String v = request.offlineVenueType();
            if (v != null && !"AT_MENTOR".equals(v) && !"INVITE_MENTOR".equals(v)) {
                throw new BadRequestException("offlineVenueType must be AT_MENTOR or INVITE_MENTOR");
            }
        }
        String track = normalizeTrack(request.requestTrack(), request.category());
        if ("non-academic".equals(track)) {
            validateNonAcademicCreate(request);
        }

        LearningRequest row = new LearningRequest();
        row.setMentee(user);
        row.setCategory(request.category());
        row.setSubcategory(request.subcategory());
        row.setMode(request.mode());
        row.setScheduleType(request.scheduleType());
        row.setPreferredSchedule(request.preferredSchedule());
        row.setLocationPreference(request.locationPreference());
        row.setOfflineVenueType(request.offlineVenueType());
        row.setRequestTrack(track);
        row.setGoals(joinCsv(request.goals()));
        row.setCurrentLevel(request.currentLevel());
        row.setLearningPreferences(joinCsv(request.learningPreferences()));
        row.setAdditionalSkills(joinCsv(request.additionalSkills()));
        row.setOtherDescription(request.otherDescription());
        row.setStatus(STATUS_PENDING);
        LearningRequest saved = learningRequestRepository.save(row);
        try {
            learningRequestNotifier.notifyNewLearningRequest(user, saved);
        } catch (Exception ignored) {
            // Never fail create because admin notification failed.
        }
        try {
            notificationService.notify(NotificationDispatchRequest.builder(NotificationEventType.LEARNING_REQUEST_CREATED)
                    .recipients(user.getId())
                    .related(NotificationRelatedEntityType.LEARNING_REQUEST, saved.getId())
                    .actionPath("/dashboard?mode=learn")
                    .var("subject", blank(saved.getSubcategory(), saved.getCategory()))
                    .var("sessionMode", blank(saved.getMode(), "online"))
                    .var("headline", "Learning request received")
                    .var("body", "We'll notify you when mentors respond.")
                    .build());
        } catch (Exception ignored) {
            // Never fail create because mentee notification failed.
        }
        String note = "non-academic".equals(track)
                ? "Matched by skill category, goals, experience level, preferences and mentor expertise"
                : "Matched by subject, location preference, availability and capability rating";
        return toResponse(saved, note);
    }

    private static String blank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return "your topic";
    }

    @Override
    @Transactional(readOnly = true)
    public List<LearningRequestResponse> listForMentee(UUID userId) {
        return learningRequestRepository.findByMentee_IdOrderByCreatedAtDesc(userId).stream()
                .map(r -> toResponse(r, null))
                .toList();
    }

    @Override
    @Transactional
    public List<LearningRequestResponse> listIncomingForMentor(UUID mentorUserId) {
        Mentor mentor = mentorRepository.findByUserIdWithExpertise(mentorUserId)
                .orElseThrow(() -> new BadRequestException("Mentor profile not found"));

        releaseExpiredConfirmations();

        List<LearningRequest> pending = learningRequestRepository.findByStatusOrderByCreatedAtDesc(STATUS_PENDING);
        List<LearningRequest> awaiting = learningRequestRepository
                .findByStatusOrderByCreatedAtDesc(STATUS_AWAITING_CONFIRMATION)
                .stream()
                .filter(r -> r.getAssignedMentor() != null && r.getAssignedMentor().getId().equals(mentor.getId()))
                .toList();

        List<LearningRequest> combined = new ArrayList<>();
        combined.addAll(awaiting);
        combined.addAll(pending);

        return combined.stream()
                .filter(r -> !r.getMentee().getId().equals(mentorUserId))
                .filter(r -> matchesMentorExpertise(mentor, r))
                .filter(r -> r.getAssignedMentor() == null || r.getAssignedMentor().getId().equals(mentor.getId()))
                .map(r -> toResponse(r, null))
                .toList();
    }

    @Override
    @Transactional
    public LearningRequestResponse acceptForMentor(UUID mentorUserId, UUID requestId) {
        Mentor mentor = mentorRepository.findByUserIdWithExpertise(mentorUserId)
                .orElseThrow(() -> new BadRequestException("Mentor profile not found"));
        LearningRequest request = learningRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Learning request not found"));

        releaseIfExpired(request);

        if (!STATUS_PENDING.equals(request.getStatus())) {
            throw new BadRequestException("Only pending requests can be accepted");
        }
        if (request.getMentee().getId().equals(mentorUserId)) {
            throw new BadRequestException("You cannot respond to your own request");
        }
        if (!matchesMentorExpertise(mentor, request)) {
            throw new BadRequestException("Request does not match your expertise");
        }
        if (request.getAssignedMentor() != null && !request.getAssignedMentor().getId().equals(mentor.getId())) {
            throw new BadRequestException("This request has already been handled by another mentor");
        }

        request.setAssignedMentor(mentor);
        request.setStatus(STATUS_AWAITING_CONFIRMATION);
        request.setConfirmationExpiresAt(Instant.now().plus(CONFIRMATION_WINDOW));
        LearningRequest saved = learningRequestRepository.save(request);
        return toResponse(saved, "Confirm within 5 minutes or the request will be released to other mentors");
    }

    @Override
    @Transactional
    public LearningRequestResponse rejectForMentor(UUID mentorUserId, UUID requestId) {
        return updateMentorDecision(mentorUserId, requestId, STATUS_REJECTED);
    }

    @Override
    @Transactional
    public LearningRequestResponse confirmForMentor(UUID mentorUserId, UUID requestId) {
        Mentor mentor = mentorRepository.findByUserIdWithExpertise(mentorUserId)
                .orElseThrow(() -> new BadRequestException("Mentor profile not found"));
        LearningRequest request = learningRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Learning request not found"));

        releaseIfExpired(request);

        if (!STATUS_AWAITING_CONFIRMATION.equals(request.getStatus())) {
            throw new BadRequestException("Only requests awaiting confirmation can be confirmed");
        }
        if (request.getAssignedMentor() == null || !request.getAssignedMentor().getId().equals(mentor.getId())) {
            throw new BadRequestException("This confirmation window belongs to another mentor");
        }

        request.setStatus(STATUS_ACCEPTED);
        request.setConfirmationExpiresAt(null);
        LearningRequest saved = learningRequestRepository.save(request);
        return toResponse(saved, "Session confirmed");
    }

    private LearningRequestResponse updateMentorDecision(UUID mentorUserId, UUID requestId, String targetStatus) {
        Mentor mentor = mentorRepository.findByUserIdWithExpertise(mentorUserId)
                .orElseThrow(() -> new BadRequestException("Mentor profile not found"));
        LearningRequest request = learningRequestRepository.findById(requestId)
                .orElseThrow(() -> new BadRequestException("Learning request not found"));

        releaseIfExpired(request);

        if (!STATUS_PENDING.equals(request.getStatus()) && !STATUS_AWAITING_CONFIRMATION.equals(request.getStatus())) {
            throw new BadRequestException("Only pending or awaiting-confirmation requests can be updated");
        }
        if (request.getMentee().getId().equals(mentorUserId)) {
            throw new BadRequestException("You cannot respond to your own request");
        }
        if (!matchesMentorExpertise(mentor, request)) {
            throw new BadRequestException("Request does not match your expertise");
        }
        if (request.getAssignedMentor() != null && !request.getAssignedMentor().getId().equals(mentor.getId())) {
            throw new BadRequestException("This request has already been handled by another mentor");
        }

        request.setAssignedMentor(mentor);
        request.setStatus(targetStatus);
        request.setConfirmationExpiresAt(null);
        LearningRequest saved = learningRequestRepository.save(request);
        return toResponse(saved, null);
    }

    private void releaseExpiredConfirmations() {
        Instant now = Instant.now();
        learningRequestRepository.findByStatusOrderByCreatedAtDesc(STATUS_AWAITING_CONFIRMATION).forEach(request -> {
            if (request.getConfirmationExpiresAt() != null && request.getConfirmationExpiresAt().isBefore(now)) {
                request.setStatus(STATUS_PENDING);
                request.setAssignedMentor(null);
                request.setConfirmationExpiresAt(null);
                learningRequestRepository.save(request);
            }
        });
    }

    private void releaseIfExpired(LearningRequest request) {
        if (STATUS_AWAITING_CONFIRMATION.equals(request.getStatus())
                && request.getConfirmationExpiresAt() != null
                && request.getConfirmationExpiresAt().isBefore(Instant.now())) {
            request.setStatus(STATUS_PENDING);
            request.setAssignedMentor(null);
            request.setConfirmationExpiresAt(null);
            learningRequestRepository.save(request);
        }
    }

    private static boolean matchesMentorExpertise(Mentor mentor, LearningRequest request) {
        if (mentor.getExpertise() == null || mentor.getExpertise().isEmpty()) {
            return false;
        }
        if (request.getCategory() == null || request.getCategory().isBlank()) {
            return false;
        }
        return mentor.getExpertise().stream().anyMatch(e ->
                e != null
                        && e.getCategory() != null
                        && e.getCategory().equalsIgnoreCase(request.getCategory()));
    }

    private static void validateNonAcademicCreate(CreateLearningRequestRequest request) {
        if (request.goals() != null && request.goals().size() > 3) {
            throw new BadRequestException("Select at most 3 goals");
        }
    }

    private static String normalizeTrack(String requestTrack, String category) {
        if (requestTrack != null && !requestTrack.isBlank()) {
            String t = requestTrack.trim().toLowerCase();
            if ("non-academic".equals(t) || "non_academic".equals(t) || "nonacademic".equals(t)) {
                return "non-academic";
            }
            if ("academic".equals(t)) {
                return "academic";
            }
        }
        return com.mentormarketplace.mentor.MentorTrack.isAcademicCategory(category)
                ? "academic"
                : "non-academic";
    }

    private static String joinCsv(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        List<String> cleaned = new ArrayList<>();
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                cleaned.add(v.trim());
            }
        }
        return cleaned.isEmpty() ? null : String.join(",", cleaned);
    }

    private static List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        String[] parts = csv.split(",");
        List<String> out = new ArrayList<>(parts.length);
        for (String p : parts) {
            if (p != null && !p.isBlank()) {
                out.add(p.trim());
            }
        }
        return out;
    }

    private static LearningRequestResponse toResponse(LearningRequest saved, String matchingNote) {
        Long remaining = null;
        if (saved.getConfirmationExpiresAt() != null
                && STATUS_AWAITING_CONFIRMATION.equals(saved.getStatus())) {
            long secs = Duration.between(Instant.now(), saved.getConfirmationExpiresAt()).getSeconds();
            remaining = Math.max(0, secs);
        }
        return new LearningRequestResponse(
                saved.getId(),
                saved.getMentee().getId(),
                saved.getCategory(),
                saved.getSubcategory(),
                saved.getMode(),
                saved.getScheduleType(),
                saved.getPreferredSchedule(),
                saved.getLocationPreference(),
                saved.getOfflineVenueType(),
                saved.getStatus(),
                matchingNote != null ? matchingNote : "",
                saved.getConfirmationExpiresAt(),
                remaining,
                saved.getRequestTrack(),
                splitCsv(saved.getGoals()),
                saved.getCurrentLevel(),
                splitCsv(saved.getLearningPreferences()),
                splitCsv(saved.getAdditionalSkills()),
                saved.getOtherDescription()
        );
    }
}
