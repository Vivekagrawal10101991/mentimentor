package com.mentormarketplace.mentor.assessment;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.mentor.assessment.config.AssessmentProperties;
import com.mentormarketplace.mentor.assessment.dto.RecordIntegrityEventRequest;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttempt;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEvent;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEventType;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityReviewFlag;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import com.mentormarketplace.mentor.assessment.repository.AssessmentIntegrityEventRepository;
import com.mentormarketplace.mentor.assessment.service.AssessmentIntegrityService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentIntegrityServiceTest {

    @Mock
    private AssessmentAttemptRepository attemptRepository;
    @Mock
    private AssessmentIntegrityEventRepository eventRepository;
    @Mock
    private MentorRepository mentorRepository;

    private AssessmentIntegrityService service;
    private Instant fixedNow;
    private Mentor mentor;
    private UUID userId;
    private UUID mentorId;
    private AssessmentAttempt active;

    @BeforeEach
    void setUp() {
        fixedNow = Instant.parse("2026-09-26T12:00:00Z");
        Clock clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        service = new AssessmentIntegrityService(
                attemptRepository,
                eventRepository,
                mentorRepository,
                new AssessmentProperties(2, 15, 20, 3),
                clock
        );
        userId = UUID.randomUUID();
        mentorId = UUID.randomUUID();
        mentor = new Mentor();
        setId(mentor, mentorId);
        active = new AssessmentAttempt();
        setId(active, UUID.randomUUID());
        active.setMentor(mentor);
        active.setAssessmentType(AssessmentType.KNOWLEDGE);
        active.setAttemptNumber(1);
        active.setStatus(AssessmentAttemptStatus.ACTIVE);
        active.setStartedAt(fixedNow.minusSeconds(60));
        active.setExpiresAt(fixedNow.plusSeconds(600));
        active.setDurationMinutes(15);
    }

    @Test
    void recordsHeadTurnAndIncrementsCounters() {
        when(mentorRepository.findByUserId(userId)).thenReturn(Optional.of(mentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.of(active));

        service.recordEventForMentor(
                userId,
                active.getId(),
                new RecordIntegrityEventRequest(
                        AssessmentIntegrityEventType.HEAD_TURN,
                        fixedNow,
                        5200L,
                        null
                )
        );

        assertEquals(1, active.getWarningCount());
        assertEquals(1, active.getHeadTurnCount());
        assertEquals(5200L, active.getTotalAttentionWarningDurationMs());
        assertEquals(fixedNow, active.getFirstWarningAt());
        verify(eventRepository).save(any(AssessmentIntegrityEvent.class));
        verify(attemptRepository).save(active);
    }

    @Test
    void reviewFlagAfterThreshold() {
        when(mentorRepository.findByUserId(userId)).thenReturn(Optional.of(mentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.of(active));

        for (int i = 0; i < 3; i++) {
            service.recordEventForMentor(
                    userId,
                    active.getId(),
                    new RecordIntegrityEventRequest(
                            AssessmentIntegrityEventType.FACE_NOT_DETECTED,
                            fixedNow.plusSeconds(i),
                            3000L,
                            null
                    )
            );
        }

        assertEquals(3, active.getWarningCount());
        assertEquals(3, active.getFaceNotDetectedCount());
        assertEquals(AssessmentIntegrityReviewFlag.REVIEW, active.getIntegrityReviewFlag());
    }

    @Test
    void rejectsEventOnInactiveAttempt() {
        active.setStatus(AssessmentAttemptStatus.SUBMITTED);
        when(mentorRepository.findByUserId(userId)).thenReturn(Optional.of(mentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.of(active));

        assertThrows(
                BadRequestException.class,
                () -> service.recordEventForMentor(
                        userId,
                        active.getId(),
                        new RecordIntegrityEventRequest(
                                AssessmentIntegrityEventType.VISIBILITY_CHANGE,
                                fixedNow,
                                null,
                                null
                        )
                )
        );
        verify(eventRepository, never()).save(any());
    }

    @Test
    void analyticsBucketsWarnings() {
        AssessmentAttempt a1 = attemptWithWarnings(1, 0, AssessmentType.KNOWLEDGE);
        AssessmentAttempt a2 = attemptWithWarnings(2, 2, AssessmentType.KNOWLEDGE);
        AssessmentAttempt a3 = attemptWithWarnings(1, 5, AssessmentType.KNOWLEDGE);
        when(attemptRepository.findForIntegrityAnalytics(
                eq(true),
                eq(AssessmentType.KNOWLEDGE),
                eq(false),
                any(),
                eq(false),
                any(),
                eq(false),
                any()
        )).thenReturn(List.of(a1, a2, a3));

        var result = service.analytics(AssessmentType.KNOWLEDGE, null, null, null);

        assertEquals(3, result.totalAttempts());
        assertEquals(1, result.zeroWarningAttempts());
        assertEquals(1, result.oneToTwoWarningAttempts());
        assertEquals(1, result.threeOrMoreWarningAttempts());
    }

    @Test
    void mentorIntegritySeparatesAttempts() {
        AssessmentAttempt k1 = attemptWithWarnings(1, 1, AssessmentType.KNOWLEDGE);
        k1.setScore(new BigDecimal("82.00"));
        k1.setStatus(AssessmentAttemptStatus.SUBMITTED);
        AssessmentAttempt k2 = attemptWithWarnings(2, 0, AssessmentType.KNOWLEDGE);
        k2.setScore(new BigDecimal("91.00"));
        k2.setStatus(AssessmentAttemptStatus.SUBMITTED);
        when(mentorRepository.findById(mentorId)).thenReturn(Optional.of(mentor));
        when(attemptRepository.findAllByMentorIdOrdered(mentorId)).thenReturn(List.of(k1, k2));
        when(eventRepository.findByAttemptIdOrderByOccurredAtAsc(any())).thenReturn(List.of());

        var response = service.getMentorIntegrity(mentorId);

        assertEquals(2, response.knowledge().attemptsUsed());
        assertEquals(0, new BigDecimal("91.00").compareTo(response.knowledge().bestScore()));
        assertEquals(1, response.knowledge().totalWarnings());
        assertEquals(0, response.pedagogy().attemptsUsed());
    }

    private AssessmentAttempt attemptWithWarnings(int number, int warnings, AssessmentType type) {
        AssessmentAttempt a = new AssessmentAttempt();
        setId(a, UUID.randomUUID());
        a.setMentor(mentor);
        a.setAssessmentType(type);
        a.setAttemptNumber(number);
        a.setStatus(AssessmentAttemptStatus.SUBMITTED);
        a.setStartedAt(fixedNow);
        a.setExpiresAt(fixedNow.plusSeconds(900));
        a.setDurationMinutes(15);
        a.setWarningCount(warnings);
        return a;
    }

    private static void setId(Object entity, UUID id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
