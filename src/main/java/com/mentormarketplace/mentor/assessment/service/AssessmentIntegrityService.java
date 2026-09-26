package com.mentormarketplace.mentor.assessment.service;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.mentor.assessment.config.AssessmentProperties;
import com.mentormarketplace.mentor.assessment.dto.AssessmentAttemptIntegrityAdminDto;
import com.mentormarketplace.mentor.assessment.dto.AssessmentIntegrityAnalyticsResponse;
import com.mentormarketplace.mentor.assessment.dto.AssessmentIntegrityEventAdminDto;
import com.mentormarketplace.mentor.assessment.dto.AssessmentTypeIntegritySummaryDto;
import com.mentormarketplace.mentor.assessment.dto.MentorAssessmentIntegrityResponse;
import com.mentormarketplace.mentor.assessment.dto.RecordIntegrityEventRequest;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttempt;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEvent;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEventType;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityReviewFlag;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import com.mentormarketplace.mentor.assessment.repository.AssessmentIntegrityEventRepository;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Assessment integrity signals are admin-only review metadata.
 * They must never feed pricing, ranking, eligibility, or mentor-facing APIs.
 */
@Service
public class AssessmentIntegrityService implements AssessmentIntegrityRecorder {

    private final AssessmentAttemptRepository attemptRepository;
    private final AssessmentIntegrityEventRepository eventRepository;
    private final MentorRepository mentorRepository;
    private final AssessmentProperties properties;
    private final Clock clock;

    public AssessmentIntegrityService(
            AssessmentAttemptRepository attemptRepository,
            AssessmentIntegrityEventRepository eventRepository,
            MentorRepository mentorRepository,
            AssessmentProperties properties,
            Clock clock
    ) {
        this.attemptRepository = attemptRepository;
        this.eventRepository = eventRepository;
        this.mentorRepository = mentorRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public void recordEventForMentor(UUID userId, UUID attemptId, RecordIntegrityEventRequest request) {
        Mentor mentor = mentorRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Mentor profile required"));
        AssessmentAttempt attempt = attemptRepository.findByIdAndMentorId(attemptId, mentor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Assessment attempt not found"));
        if (attempt.getStatus() != AssessmentAttemptStatus.ACTIVE) {
            throw new BadRequestException("Integrity events can only be recorded for an active attempt");
        }
        applyEvent(attempt, request);
    }

    /**
     * Records a terminating environment event when the attempt ends (idempotent-ish via counters).
     */
    @Transactional
    public void recordTerminationSignal(AssessmentAttempt attempt, AssessmentIntegrityEventType type) {
        if (type == null) {
            return;
        }
        applyEvent(
                attempt,
                new RecordIntegrityEventRequest(type, clock.instant(), null, null)
        );
    }

    @Transactional(readOnly = true)
    public MentorAssessmentIntegrityResponse getMentorIntegrity(UUID mentorId) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        List<AssessmentAttempt> all = attemptRepository.findAllByMentorIdOrdered(mentor.getId());
        return new MentorAssessmentIntegrityResponse(
                mentor.getId(),
                buildTypeSummary(AssessmentType.KNOWLEDGE, "Academic Test", all),
                buildTypeSummary(AssessmentType.PEDAGOGY, "Pedagogy Assessment", all)
        );
    }

    @Transactional(readOnly = true)
    public AssessmentIntegrityAnalyticsResponse analytics(
            AssessmentType type,
            Instant from,
            Instant to,
            UUID mentorId
    ) {
        // Postgres cannot infer JDBC types for null Instant/UUID in ":param is null OR …".
        // Use explicit presence flags and non-null placeholders instead.
        Instant fromTs = from != null ? from : Instant.EPOCH;
        Instant toTs = to != null ? to : Instant.parse("9999-12-31T23:59:59Z");
        UUID mentorFilter = mentorId != null ? mentorId : new UUID(0L, 0L);
        AssessmentType typeFilter = type != null ? type : AssessmentType.KNOWLEDGE;

        List<AssessmentAttempt> attempts = attemptRepository.findForIntegrityAnalytics(
                type != null,
                typeFilter,
                from != null,
                fromTs,
                to != null,
                toTs,
                mentorId != null,
                mentorFilter
        );
        long total = attempts.size();
        if (total == 0) {
            return new AssessmentIntegrityAnalyticsResponse(
                    type,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    List.of()
            );
        }

        long warningSum = 0;
        long slot1Sum = 0;
        long slot1Count = 0;
        long slot2Sum = 0;
        long slot2Count = 0;
        long zero = 0;
        long oneTwo = 0;
        long threePlus = 0;
        Map<Integer, Long> distribution = new TreeMap<>();

        for (AssessmentAttempt a : attempts) {
            int w = a.getWarningCount();
            warningSum += w;
            distribution.merge(w, 1L, Long::sum);
            if (a.getAttemptNumber() == 1) {
                slot1Sum += w;
                slot1Count++;
            } else if (a.getAttemptNumber() == 2) {
                slot2Sum += w;
                slot2Count++;
            }
            if (w == 0) {
                zero++;
            } else if (w <= 2) {
                oneTwo++;
            } else {
                threePlus++;
            }
        }

        List<AssessmentIntegrityAnalyticsResponse.WarningCountBucket> buckets = new ArrayList<>();
        for (Map.Entry<Integer, Long> e : distribution.entrySet()) {
            buckets.add(new AssessmentIntegrityAnalyticsResponse.WarningCountBucket(e.getKey(), e.getValue()));
        }

        return new AssessmentIntegrityAnalyticsResponse(
                type,
                total,
                round2((double) warningSum / total),
                slot1Count == 0 ? 0 : round2((double) slot1Sum / slot1Count),
                slot2Count == 0 ? 0 : round2((double) slot2Sum / slot2Count),
                zero,
                oneTwo,
                threePlus,
                round2(100.0 * zero / total),
                round2(100.0 * oneTwo / total),
                round2(100.0 * threePlus / total),
                buckets
        );
    }

    private void applyEvent(AssessmentAttempt attempt, RecordIntegrityEventRequest request) {
        Instant when = request.timestamp() != null ? request.timestamp() : clock.instant();
        Long durationMs = request.durationMs();

        AssessmentIntegrityEvent event = new AssessmentIntegrityEvent();
        event.setAttempt(attempt);
        event.setEventType(request.eventType());
        event.setOccurredAt(when);
        event.setDurationMs(durationMs);
        if (request.metadataJson() != null && !request.metadataJson().isBlank()) {
            event.setMetadataJson(request.metadataJson().trim());
        }
        eventRepository.save(event);

        attempt.setWarningCount(attempt.getWarningCount() + 1);
        if (attempt.getFirstWarningAt() == null) {
            attempt.setFirstWarningAt(when);
        }
        attempt.setLastWarningAt(when);
        if (durationMs != null && durationMs > 0) {
            attempt.setTotalAttentionWarningDurationMs(
                    attempt.getTotalAttentionWarningDurationMs() + durationMs
            );
        }

        switch (request.eventType()) {
            case FACE_NOT_DETECTED -> attempt.setFaceNotDetectedCount(attempt.getFaceNotDetectedCount() + 1);
            case HEAD_TURN -> attempt.setHeadTurnCount(attempt.getHeadTurnCount() + 1);
            case VISIBILITY_CHANGE -> attempt.setVisibilityWarningCount(attempt.getVisibilityWarningCount() + 1);
            case FULLSCREEN_EXIT -> attempt.setFullscreenExitCount(attempt.getFullscreenExitCount() + 1);
            case ATTENTION_WARNING -> {
                // generic attention bucket — counted in warningCount only
            }
        }

        if (attempt.getWarningCount() >= properties.integrityReviewWarningThreshold()) {
            attempt.setIntegrityReviewFlag(AssessmentIntegrityReviewFlag.REVIEW);
        }
        attemptRepository.save(attempt);
    }

    private AssessmentTypeIntegritySummaryDto buildTypeSummary(
            AssessmentType type,
            String displayName,
            List<AssessmentAttempt> all
    ) {
        List<AssessmentAttempt> typed = all.stream()
                .filter(a -> a.getAssessmentType() == type)
                .filter(a -> a.getStatus() != AssessmentAttemptStatus.VOIDED)
                .sorted(Comparator.comparingInt(AssessmentAttempt::getAttemptNumber))
                .toList();

        List<AssessmentAttemptIntegrityAdminDto> attemptDtos = new ArrayList<>();
        int totalWarnings = 0;
        BigDecimal best = null;
        BigDecimal latestScore = null;
        AssessmentAttemptStatus latestStatus = null;

        for (AssessmentAttempt a : typed) {
            totalWarnings += a.getWarningCount();
            if (a.getScore() != null) {
                if (best == null || a.getScore().compareTo(best) > 0) {
                    best = a.getScore();
                }
                latestScore = a.getScore();
            }
            latestStatus = a.getStatus();
            attemptDtos.add(toAttemptDto(a, true));
        }

        int used = typed.size();
        double perAttempt = used == 0 ? 0 : round2((double) totalWarnings / used);
        return new AssessmentTypeIntegritySummaryDto(
                type,
                displayName,
                latestScore,
                best,
                used,
                totalWarnings,
                perAttempt,
                latestStatus,
                attemptDtos
        );
    }

    private AssessmentAttemptIntegrityAdminDto toAttemptDto(AssessmentAttempt a, boolean includeEvents) {
        List<AssessmentIntegrityEventAdminDto> events = List.of();
        if (includeEvents) {
            events = eventRepository.findByAttemptIdOrderByOccurredAtAsc(a.getId()).stream()
                    .map(e -> new AssessmentIntegrityEventAdminDto(
                            e.getId(),
                            a.getId(),
                            e.getEventType(),
                            e.getOccurredAt(),
                            e.getDurationMs(),
                            e.getMetadataJson()
                    ))
                    .toList();
        }
        return new AssessmentAttemptIntegrityAdminDto(
                a.getId(),
                a.getAssessmentType(),
                a.getAttemptNumber(),
                a.getStatus(),
                a.getScore(),
                a.getRating(),
                a.getStartedAt(),
                a.getSubmittedAt(),
                a.getTerminatedAt(),
                a.getTerminationReason(),
                a.getWarningCount(),
                a.getFaceNotDetectedCount(),
                a.getHeadTurnCount(),
                a.getVisibilityWarningCount(),
                a.getFullscreenExitCount(),
                a.getTotalAttentionWarningDurationMs(),
                a.getFirstWarningAt(),
                a.getLastWarningAt(),
                a.getIntegrityReviewFlag(),
                events
        );
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
