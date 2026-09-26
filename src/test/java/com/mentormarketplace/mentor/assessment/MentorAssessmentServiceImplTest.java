package com.mentormarketplace.mentor.assessment;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.mentor.assessment.config.AssessmentProperties;
import com.mentormarketplace.mentor.assessment.dto.AssessmentAttemptResponse;
import com.mentormarketplace.mentor.assessment.dto.SubmitAttemptRequest;
import com.mentormarketplace.mentor.assessment.dto.TerminateAttemptRequest;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttempt;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentTerminationReason;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import com.mentormarketplace.mentor.assessment.repository.AssessmentIntegrityEventRepository;
import com.mentormarketplace.mentor.assessment.service.AssessmentIntegrityRecorder;
import com.mentormarketplace.mentor.assessment.service.impl.MentorAssessmentServiceImpl;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MentorAssessmentServiceImplTest {

    @Mock
    private AssessmentAttemptRepository attemptRepository;
    @Mock
    private AssessmentIntegrityEventRepository integrityEventRepository;
    @Mock
    private MentorRepository mentorRepository;
    @Mock
    private AssessmentIntegrityRecorder integrityService;

    private MentorAssessmentServiceImpl service;
    private Instant fixedNow;
    private Mentor academicMentor;
    private UUID userId;
    private UUID mentorId;

    @BeforeEach
    void setUp() {
        fixedNow = Instant.parse("2026-09-26T10:00:00Z");
        Clock clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        AssessmentProperties properties = new AssessmentProperties(2, 15, 20, 5);
        service = new MentorAssessmentServiceImpl(
                attemptRepository,
                integrityEventRepository,
                mentorRepository,
                properties,
                integrityService,
                clock
        );

        userId = UUID.randomUUID();
        mentorId = UUID.randomUUID();
        academicMentor = new Mentor();
        setId(academicMentor, mentorId);
        academicMentor.setExpertise(new ArrayList<>(List.of(new MentorExpertise("mathematics", "School Mathematics"))));
        academicMentor.setOnboardingStatus("IN_PROGRESS");
        academicMentor.setOnboardingStep(3);
        lenient().when(attemptRepository.findAllByMentorAndTypeOrderByAttemptDesc(any(), any()))
                .thenReturn(List.of());
    }

    @Test
    void startAttempt_createsFirstAttemptWithServerExpiry() {
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByMentorAndTypeAndStatus(
                mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.ACTIVE))
                .thenReturn(List.of());
        when(attemptRepository.countByMentorIdAndAssessmentTypeAndStatusNot(mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.VOIDED))
                .thenReturn(0L, 1L);
        when(attemptRepository.save(any(AssessmentAttempt.class))).thenAnswer(inv -> {
            AssessmentAttempt a = inv.getArgument(0);
            setId(a, UUID.randomUUID());
            return a;
        });

        AssessmentAttemptResponse response = service.startAttempt(userId, AssessmentType.KNOWLEDGE);

        assertEquals(1, response.attemptNumber());
        assertEquals(AssessmentAttemptStatus.ACTIVE, response.status());
        assertEquals(fixedNow, response.startedAt());
        assertEquals(fixedNow.plusSeconds(15 * 60), response.expiresAt());
        assertEquals(15, response.durationMinutes());
        assertEquals(1, response.attemptsRemaining());
    }

    @Test
    void startAttempt_rejectsThirdAttempt() {
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByMentorAndTypeAndStatus(
                mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.ACTIVE))
                .thenReturn(List.of());
        when(attemptRepository.countByMentorIdAndAssessmentTypeAndStatusNot(mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.VOIDED))
                .thenReturn(2L);

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> service.startAttempt(userId, AssessmentType.KNOWLEDGE)
        );
        assertEquals("No attempts remaining for this assessment", ex.getMessage());
        verify(attemptRepository, never()).save(any());
    }

    @Test
    void startAttempt_returnsExistingActiveInsteadOfCreatingNew() {
        AssessmentAttempt active = activeAttempt(1, AssessmentType.KNOWLEDGE);
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByMentorAndTypeAndStatus(
                mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.ACTIVE))
                .thenReturn(List.of(active));
        when(attemptRepository.countByMentorIdAndAssessmentTypeAndStatusNot(mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.VOIDED))
                .thenReturn(1L);

        AssessmentAttemptResponse response = service.startAttempt(userId, AssessmentType.KNOWLEDGE);

        assertEquals(active.getId(), response.attemptId());
        assertEquals(1, response.attemptNumber());
        verify(attemptRepository, never()).save(any());
    }

    @Test
    void submitAttempt_rejectsExpired() {
        AssessmentAttempt active = activeAttempt(1, AssessmentType.KNOWLEDGE);
        active.setQuizEnteredAt(fixedNow.minusSeconds(120));
        active.setExpiresAt(fixedNow.minusSeconds(1));
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.of(active));

        assertThrows(
                BadRequestException.class,
                () -> service.submitAttempt(
                        userId,
                        active.getId(),
                        new SubmitAttemptRequest(new BigDecimal("80"), new BigDecimal("4.00"), null)
                )
        );
        assertEquals(AssessmentAttemptStatus.EXPIRED, active.getStatus());
    }

    @Test
    void submitAttempt_rejectsDuplicate() {
        AssessmentAttempt submitted = activeAttempt(1, AssessmentType.PEDAGOGY);
        submitted.setStatus(AssessmentAttemptStatus.SUBMITTED);
        submitted.setSubmittedAt(fixedNow.minusSeconds(60));
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByIdAndMentorId(submitted.getId(), mentorId))
                .thenReturn(Optional.of(submitted));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> service.submitAttempt(
                        userId,
                        submitted.getId(),
                        new SubmitAttemptRequest(new BigDecimal("100"), new BigDecimal("5.00"), null)
                )
        );
        assertEquals("This attempt has already been submitted", ex.getMessage());
    }

    @Test
    void terminateAttempt_fullscreenExit() {
        AssessmentAttempt active = activeAttempt(1, AssessmentType.KNOWLEDGE);
        active.setQuizEnteredAt(fixedNow.minusSeconds(30));
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.of(active));
        when(attemptRepository.countByMentorIdAndAssessmentTypeAndStatusNot(mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.VOIDED))
                .thenReturn(1L);

        AssessmentAttemptResponse response = service.terminateAttempt(
                userId,
                active.getId(),
                new TerminateAttemptRequest(AssessmentTerminationReason.FULLSCREEN_EXIT)
        );

        assertEquals(AssessmentAttemptStatus.TERMINATED, response.status());
        assertEquals(AssessmentTerminationReason.FULLSCREEN_EXIT, response.terminationReason());
        ArgumentCaptor<AssessmentAttempt> captor = ArgumentCaptor.forClass(AssessmentAttempt.class);
        verify(attemptRepository).save(captor.capture());
        assertEquals(AssessmentAttemptStatus.TERMINATED, captor.getValue().getStatus());
    }

    @Test
    void terminateBeforeQuizEntered_voidsWithoutConsumingAttempt() {
        AssessmentAttempt active = activeAttempt(1, AssessmentType.KNOWLEDGE);
        // quizEnteredAt left null — setup never completed
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.of(active));
        when(attemptRepository.countByMentorIdAndAssessmentTypeAndStatusNot(mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.VOIDED))
                .thenReturn(0L);

        AssessmentAttemptResponse response = service.terminateAttempt(
                userId,
                active.getId(),
                new TerminateAttemptRequest(AssessmentTerminationReason.FULLSCREEN_EXIT)
        );

        assertEquals(AssessmentAttemptStatus.VOIDED, response.status());
        assertEquals(2, response.attemptsRemaining());
        verify(attemptRepository).delete(active);
    }

    @Test
    void terminateAttempt_prematureTimeExpired_keepsAttemptActive() {
        AssessmentAttempt active = activeAttempt(1, AssessmentType.KNOWLEDGE);
        active.setQuizEnteredAt(fixedNow.minusSeconds(5));
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.of(active));
        when(attemptRepository.countByMentorIdAndAssessmentTypeAndStatusNot(mentorId, AssessmentType.KNOWLEDGE, AssessmentAttemptStatus.VOIDED))
                .thenReturn(1L);

        AssessmentAttemptResponse response = service.terminateAttempt(
                userId,
                active.getId(),
                new TerminateAttemptRequest(AssessmentTerminationReason.TIME_EXPIRED)
        );

        assertEquals(AssessmentAttemptStatus.ACTIVE, response.status());
        verify(attemptRepository, never()).save(active);
    }

    @Test
    void terminateAttempt_cannotTerminateAnotherMentorsAttempt() {
        UUID otherMentorId = UUID.randomUUID();
        AssessmentAttempt active = activeAttempt(1, AssessmentType.KNOWLEDGE);
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(academicMentor));
        when(attemptRepository.findByIdAndMentorId(active.getId(), mentorId)).thenReturn(Optional.empty());

        assertThrows(
                com.mentormarketplace.common.exception.ResourceNotFoundException.class,
                () -> service.terminateAttempt(
                        userId,
                        active.getId(),
                        new TerminateAttemptRequest(AssessmentTerminationReason.OTHER)
                )
        );
        verify(attemptRepository, never()).save(eq(active));
        assertEquals(otherMentorId != mentorId, true);
    }

    @Test
    void nonAcademicMentor_cannotStart() {
        Mentor nonAcademic = new Mentor();
        setId(nonAcademic, mentorId);
        nonAcademic.setExpertise(new ArrayList<>(List.of(new MentorExpertise("dance", "Classical"))));
        when(mentorRepository.findByUserIdWithExpertise(userId)).thenReturn(Optional.of(nonAcademic));

        assertThrows(
                BadRequestException.class,
                () -> service.startAttempt(userId, AssessmentType.KNOWLEDGE)
        );
    }

    private AssessmentAttempt activeAttempt(int number, AssessmentType type) {
        AssessmentAttempt attempt = new AssessmentAttempt();
        setId(attempt, UUID.randomUUID());
        attempt.setMentor(academicMentor);
        attempt.setAssessmentType(type);
        attempt.setAttemptNumber(number);
        attempt.setStatus(AssessmentAttemptStatus.ACTIVE);
        attempt.setStartedAt(fixedNow.minusSeconds(60));
        attempt.setExpiresAt(fixedNow.plusSeconds(14 * 60));
        attempt.setDurationMinutes(type == AssessmentType.PEDAGOGY ? 20 : 15);
        return attempt;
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
