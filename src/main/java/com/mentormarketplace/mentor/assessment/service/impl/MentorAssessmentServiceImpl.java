package com.mentormarketplace.mentor.assessment.service.impl;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.mentor.MentorTrack;
import com.mentormarketplace.mentor.assessment.config.AssessmentProperties;
import com.mentormarketplace.mentor.assessment.dto.AssessmentAttemptResponse;
import com.mentormarketplace.mentor.assessment.dto.AssessmentSessionSummaryResponse;
import com.mentormarketplace.mentor.assessment.dto.RecordIntegrityEventRequest;
import com.mentormarketplace.mentor.assessment.dto.SaveAttemptAnswersRequest;
import com.mentormarketplace.mentor.assessment.dto.SubmitAttemptRequest;
import com.mentormarketplace.mentor.assessment.dto.TerminateAttemptRequest;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttempt;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEventType;
import com.mentormarketplace.mentor.assessment.model.AssessmentTerminationReason;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import com.mentormarketplace.mentor.assessment.repository.AssessmentIntegrityEventRepository;
import com.mentormarketplace.mentor.assessment.service.AssessmentIntegrityRecorder;
import com.mentormarketplace.mentor.assessment.service.MentorAssessmentService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorTestStatus;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MentorAssessmentServiceImpl implements MentorAssessmentService {

    private final AssessmentAttemptRepository attemptRepository;
    private final AssessmentIntegrityEventRepository integrityEventRepository;
    private final MentorRepository mentorRepository;
    private final AssessmentProperties properties;
    private final AssessmentIntegrityRecorder integrityService;
    private final Clock clock;

    public MentorAssessmentServiceImpl(
            AssessmentAttemptRepository attemptRepository,
            AssessmentIntegrityEventRepository integrityEventRepository,
            MentorRepository mentorRepository,
            AssessmentProperties properties,
            AssessmentIntegrityRecorder integrityService,
            Clock clock
    ) {
        this.attemptRepository = attemptRepository;
        this.integrityEventRepository = integrityEventRepository;
        this.mentorRepository = mentorRepository;
        this.properties = properties;
        this.integrityService = integrityService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AssessmentSessionSummaryResponse getSessionSummary(UUID userId, AssessmentType type) {
        Mentor mentor = requireAcademicMentor(userId);
        reclaimUnusedSetupAttempts(mentor.getId(), type);
        expireActiveIfNeeded(mentor.getId(), type);
        return buildSummary(mentor, type);
    }

    @Override
    @Transactional
    public AssessmentAttemptResponse getCurrentAttempt(UUID userId, AssessmentType type) {
        Mentor mentor = requireAcademicMentor(userId);
        reclaimUnusedSetupAttempts(mentor.getId(), type);
        AssessmentAttempt active = expireActiveIfNeeded(mentor.getId(), type);
        if (active == null) {
            throw new ResourceNotFoundException("No active assessment attempt");
        }
        return toResponse(active, mentor.getId(), type);
    }

    @Override
    @Transactional
    public AssessmentAttemptResponse startAttempt(UUID userId, AssessmentType type) {
        Mentor mentor = requireAcademicMentor(userId);
        reclaimUnusedSetupAttempts(mentor.getId(), type);
        AssessmentAttempt existingActive = expireActiveIfNeeded(mentor.getId(), type);
        if (existingActive != null) {
            // Resume — do not create a new attempt on refresh/re-start.
            return toResponse(existingActive, mentor.getId(), type);
        }

        long used = countConsumedAttempts(mentor.getId(), type);
        if (used >= properties.maxAttempts()) {
            throw new BadRequestException("No attempts remaining for this assessment");
        }

        Instant now = clock.instant();
        int duration = properties.durationMinutes(type);
        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setMentor(mentor);
        attempt.setAssessmentType(type);
        attempt.setAttemptNumber((int) used + 1);
        attempt.setStatus(AssessmentAttemptStatus.ACTIVE);
        attempt.setStartedAt(now);
        attempt.setExpiresAt(now.plus(duration, ChronoUnit.MINUTES));
        attempt.setDurationMinutes(duration);
        // quizEnteredAt stays null until the quiz UI confirms entry.

        AssessmentAttempt saved = attemptRepository.save(attempt);
        return toResponse(saved, mentor.getId(), type);
    }

    @Override
    @Transactional
    public AssessmentAttemptResponse submitAttempt(UUID userId, UUID attemptId, SubmitAttemptRequest request) {
        Mentor mentor = requireAcademicMentor(userId);
        AssessmentAttempt attempt = requireOwnedAttempt(attemptId, mentor.getId());
        expireIfPastDeadline(attempt);

        if (attempt.getStatus() == AssessmentAttemptStatus.SUBMITTED) {
            throw new BadRequestException("This attempt has already been submitted");
        }
        if (attempt.getStatus() != AssessmentAttemptStatus.ACTIVE) {
            throw new BadRequestException("This attempt is no longer active");
        }
        if (!clock.instant().isBefore(attempt.getExpiresAt())) {
            attempt.setStatus(AssessmentAttemptStatus.EXPIRED);
            attempt.setTerminatedAt(clock.instant());
            attempt.setTerminationReason(AssessmentTerminationReason.TIME_EXPIRED);
            attemptRepository.save(attempt);
            throw new BadRequestException("This attempt has expired");
        }

        Instant now = clock.instant();
        attempt.setStatus(AssessmentAttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(now);
        attempt.setScore(scale(request.score(), 2));
        attempt.setRating(scale(request.rating(), 2));
        if (request.answersJson() != null && !request.answersJson().isBlank()) {
            attempt.setAnswersJson(request.answersJson());
        }
        attemptRepository.save(attempt);

        applyScoreToMentor(mentor, attempt.getAssessmentType(), attempt.getScore(), attempt.getRating());
        mentorRepository.save(mentor);

        return toResponse(attempt, mentor.getId(), attempt.getAssessmentType());
    }

    @Override
    @Transactional
    public AssessmentAttemptResponse terminateAttempt(
            UUID userId,
            UUID attemptId,
            TerminateAttemptRequest request
    ) {
        Mentor mentor = requireAcademicMentor(userId);
        AssessmentAttempt attempt = requireOwnedAttempt(attemptId, mentor.getId());
        expireIfPastDeadline(attempt);

        if (attempt.getStatus() == AssessmentAttemptStatus.VOIDED) {
            return voidUnusedSetupAttempt(attempt, mentor.getId(), AssessmentTerminationReason.SETUP_ABANDONED);
        }
        if (attempt.getStatus() == AssessmentAttemptStatus.SUBMITTED) {
            throw new BadRequestException("This attempt has already been submitted");
        }
        if (attempt.getStatus() == AssessmentAttemptStatus.TERMINATED
                || attempt.getStatus() == AssessmentAttemptStatus.EXPIRED) {
            return toResponse(attempt, mentor.getId(), attempt.getAssessmentType());
        }
        if (attempt.getStatus() != AssessmentAttemptStatus.ACTIVE) {
            throw new BadRequestException("This attempt is no longer active");
        }

        Instant now = clock.instant();
        AssessmentTerminationReason reason = request.reason();

        // Setup never completed — do not consume an attempt slot.
        if (attempt.getQuizEnteredAt() == null) {
            return voidUnusedSetupAttempt(attempt, mentor.getId(), reason);
        }

        // Client TIME_EXPIRED is advisory only. Never burn an attempt when the
        // server clock says time remains (guards against client timer races).
        if (reason == AssessmentTerminationReason.TIME_EXPIRED
                && now.isBefore(attempt.getExpiresAt())) {
            return toResponse(attempt, mentor.getId(), attempt.getAssessmentType());
        }

        // Capture environment integrity signal before closing the attempt.
        // Does not affect score, pricing, or eligibility.
        if (reason == AssessmentTerminationReason.FULLSCREEN_EXIT) {
            integrityService.recordTerminationSignal(attempt, AssessmentIntegrityEventType.FULLSCREEN_EXIT);
        } else if (reason == AssessmentTerminationReason.TAB_EXIT) {
            integrityService.recordTerminationSignal(attempt, AssessmentIntegrityEventType.VISIBILITY_CHANGE);
        }

        if (!now.isBefore(attempt.getExpiresAt())
                || reason == AssessmentTerminationReason.TIME_EXPIRED) {
            attempt.setStatus(AssessmentAttemptStatus.EXPIRED);
            attempt.setTerminationReason(AssessmentTerminationReason.TIME_EXPIRED);
        } else {
            attempt.setStatus(AssessmentAttemptStatus.TERMINATED);
            attempt.setTerminationReason(reason);
        }
        attempt.setTerminatedAt(now);
        attemptRepository.save(attempt);
        return toResponse(attempt, mentor.getId(), attempt.getAssessmentType());
    }

    @Override
    @Transactional
    public AssessmentAttemptResponse confirmQuizEntered(UUID userId, UUID attemptId) {
        Mentor mentor = requireAcademicMentor(userId);
        AssessmentAttempt attempt = requireOwnedAttempt(attemptId, mentor.getId());
        expireIfPastDeadline(attempt);
        if (attempt.getStatus() != AssessmentAttemptStatus.ACTIVE) {
            throw new BadRequestException("This attempt is no longer active");
        }
        if (attempt.getQuizEnteredAt() == null) {
            attempt.setQuizEnteredAt(clock.instant());
            attemptRepository.save(attempt);
        }
        return toResponse(attempt, mentor.getId(), attempt.getAssessmentType());
    }

    @Override
    @Transactional
    public void recordIntegrityEvent(UUID userId, UUID attemptId, RecordIntegrityEventRequest request) {
        integrityService.recordEventForMentor(userId, attemptId, request);
    }

    @Override
    @Transactional
    public AssessmentAttemptResponse saveAnswers(UUID userId, UUID attemptId, SaveAttemptAnswersRequest request) {
        Mentor mentor = requireAcademicMentor(userId);
        AssessmentAttempt attempt = requireOwnedAttempt(attemptId, mentor.getId());
        expireIfPastDeadline(attempt);

        if (attempt.getStatus() != AssessmentAttemptStatus.ACTIVE) {
            throw new BadRequestException("This attempt is no longer active");
        }
        if (!clock.instant().isBefore(attempt.getExpiresAt())) {
            closeExpiredAttempt(attempt);
            throw new BadRequestException("This attempt has expired");
        }

        if (attempt.getQuizEnteredAt() == null) {
            attempt.setQuizEnteredAt(clock.instant());
        }
        attempt.setAnswersJson(request.answersJson());
        attemptRepository.save(attempt);
        return toResponse(attempt, mentor.getId(), attempt.getAssessmentType());
    }

    private AssessmentSessionSummaryResponse buildSummary(Mentor mentor, AssessmentType type) {
        List<AssessmentAttempt> all = attemptRepository.findAllByMentorAndTypeOrderByAttemptDesc(
                mentor.getId(), type);
        List<AssessmentAttempt> consumed = all.stream()
                .filter(a -> a.getStatus() != AssessmentAttemptStatus.VOIDED)
                .toList();
        int used = consumed.size();
        int remaining = Math.max(0, properties.maxAttempts() - used);
        AssessmentAttempt active = all.stream()
                .filter(a -> a.getStatus() == AssessmentAttemptStatus.ACTIVE)
                .findFirst()
                .orElse(null);
        AssessmentAttempt latest = consumed.isEmpty() ? null : consumed.getFirst();
        boolean canStart = active != null || remaining > 0;

        return new AssessmentSessionSummaryResponse(
                type,
                properties.maxAttempts(),
                used,
                remaining,
                canStart,
                active == null ? null : toResponse(active, mentor.getId(), type),
                latest == null ? null : toResponse(latest, mentor.getId(), type),
                displayName(type),
                properties.durationMinutes(type)
        );
    }

    private AssessmentAttempt expireActiveIfNeeded(UUID mentorId, AssessmentType type) {
        List<AssessmentAttempt> actives = attemptRepository.findByMentorAndTypeAndStatus(
                mentorId, type, AssessmentAttemptStatus.ACTIVE);
        AssessmentAttempt kept = null;
        Instant now = clock.instant();
        for (AssessmentAttempt active : actives) {
            if (!now.isBefore(active.getExpiresAt())) {
                closeExpiredAttempt(active);
            } else if (kept == null) {
                kept = active;
            } else {
                // Defensive: only one ACTIVE should exist; void extras that never entered quiz.
                if (active.getQuizEnteredAt() == null) {
                    deleteAttemptFully(active);
                } else {
                    active.setStatus(AssessmentAttemptStatus.TERMINATED);
                    active.setTerminatedAt(now);
                    active.setTerminationReason(AssessmentTerminationReason.OTHER);
                    attemptRepository.save(active);
                }
            }
        }
        return kept;
    }

    private void expireIfPastDeadline(AssessmentAttempt attempt) {
        if (attempt.getStatus() == AssessmentAttemptStatus.ACTIVE
                && !clock.instant().isBefore(attempt.getExpiresAt())) {
            closeExpiredAttempt(attempt);
        }
    }

    private void closeExpiredAttempt(AssessmentAttempt attempt) {
        Instant now = clock.instant();
        if (attempt.getQuizEnteredAt() == null) {
            // Timer ran out before the mentor ever entered the quiz UI — do not consume a slot.
            deleteAttemptFully(attempt);
            attempt.setStatus(AssessmentAttemptStatus.VOIDED);
            attempt.setTerminatedAt(now);
            attempt.setTerminationReason(AssessmentTerminationReason.SETUP_ABANDONED);
            return;
        }
        attempt.setStatus(AssessmentAttemptStatus.EXPIRED);
        attempt.setTerminatedAt(now);
        attempt.setTerminationReason(AssessmentTerminationReason.TIME_EXPIRED);
        attemptRepository.save(attempt);
    }

    private AssessmentAttemptResponse voidUnusedSetupAttempt(
            AssessmentAttempt attempt,
            UUID mentorId,
            AssessmentTerminationReason reason
    ) {
        AssessmentType type = attempt.getAssessmentType();
        if (attempt.getStatus() != AssessmentAttemptStatus.VOIDED) {
            deleteAttemptFully(attempt);
        }
        AssessmentTerminationReason voidReason = reason == AssessmentTerminationReason.TIME_EXPIRED
                || reason == null
                ? AssessmentTerminationReason.SETUP_ABANDONED
                : reason;
        long used = countConsumedAttempts(mentorId, type);
        int remaining = Math.max(0, properties.maxAttempts() - (int) used);
        return new AssessmentAttemptResponse(
                attempt.getId(),
                type,
                attempt.getAttemptNumber(),
                properties.maxAttempts(),
                remaining,
                AssessmentAttemptStatus.VOIDED,
                attempt.getStartedAt(),
                attempt.getExpiresAt(),
                null,
                clock.instant(),
                voidReason,
                attempt.getDurationMinutes(),
                null,
                null,
                null,
                null,
                clock.instant()
        );
    }

    /**
     * Removes attempts that expired/terminated before the quiz was ever entered,
     * so mentors regain the attempt slot (fixes prior "expired without starting" cases).
     */
    private void reclaimUnusedSetupAttempts(UUID mentorId, AssessmentType type) {
        List<AssessmentAttempt> all = attemptRepository.findAllByMentorAndTypeOrderByAttemptDesc(mentorId, type);
        for (AssessmentAttempt attempt : all) {
            if (attempt.getStatus() == AssessmentAttemptStatus.ACTIVE) {
                continue;
            }
            if (attempt.getStatus() == AssessmentAttemptStatus.SUBMITTED) {
                continue;
            }
            if (attempt.getQuizEnteredAt() != null) {
                continue;
            }
            if (attempt.getScore() != null) {
                continue;
            }
            deleteAttemptFully(attempt);
        }
    }

    private void deleteAttemptFully(AssessmentAttempt attempt) {
        integrityEventRepository.deleteByAttemptId(attempt.getId());
        attemptRepository.delete(attempt);
        attemptRepository.flush();
    }

    private long countConsumedAttempts(UUID mentorId, AssessmentType type) {
        return attemptRepository.countByMentorIdAndAssessmentTypeAndStatusNot(
                mentorId, type, AssessmentAttemptStatus.VOIDED
        );
    }

    private Mentor requireAcademicMentor(UUID userId) {
        Mentor mentor = mentorRepository.findByUserIdWithExpertise(userId)
                .orElseThrow(() -> new BadRequestException("Mentor profile required"));
        if (MentorTrack.isNonAcademicOnly(mentor)) {
            throw new BadRequestException("Assessments are only available for academic mentors");
        }
        return mentor;
    }

    private AssessmentAttempt requireOwnedAttempt(UUID attemptId, UUID mentorId) {
        return attemptRepository.findByIdAndMentorId(attemptId, mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment attempt not found"));
    }

    private void applyScoreToMentor(
            Mentor mentor,
            AssessmentType type,
            BigDecimal score,
            BigDecimal rating
    ) {
        if (type == AssessmentType.KNOWLEDGE) {
            mentor.setKnowledgeScore(score);
            mentor.setKnowledgeRating(rating);
            mentor.setTestStatus(MentorTestStatus.COMPLETED);
        } else {
            mentor.setPedagogyScore(score);
            mentor.setPedagogyRating(rating);
        }
        int step = type == AssessmentType.KNOWLEDGE ? 4 : 5;
        mentor.setOnboardingStep(Math.max(mentor.getOnboardingStep(), step));
        if (!"COMPLETED".equalsIgnoreCase(mentor.getOnboardingStatus())) {
            mentor.setOnboardingStatus("IN_PROGRESS");
        }
    }

    private AssessmentAttemptResponse toResponse(AssessmentAttempt attempt, UUID mentorId, AssessmentType type) {
        long used = countConsumedAttempts(mentorId, type);
        int remaining = Math.max(0, properties.maxAttempts() - (int) used);
        return new AssessmentAttemptResponse(
                attempt.getId(),
                attempt.getAssessmentType(),
                attempt.getAttemptNumber(),
                properties.maxAttempts(),
                remaining,
                attempt.getStatus(),
                attempt.getStartedAt(),
                attempt.getExpiresAt(),
                attempt.getSubmittedAt(),
                attempt.getTerminatedAt(),
                attempt.getTerminationReason(),
                attempt.getDurationMinutes(),
                attempt.getQuizEnteredAt(),
                attempt.getScore(),
                attempt.getRating(),
                attempt.getAnswersJson(),
                clock.instant()
        );
    }

    private static String displayName(AssessmentType type) {
        return type == AssessmentType.PEDAGOGY ? "Pedagogy Assessment" : "Knowledge Assessment";
    }

    private static BigDecimal scale(BigDecimal value, int scale) {
        return value.setScale(scale, RoundingMode.HALF_UP);
    }
}
