package com.mentormarketplace.mentor.assessment.controller;

import com.mentormarketplace.mentor.assessment.dto.AssessmentAttemptResponse;
import com.mentormarketplace.mentor.assessment.dto.AssessmentSessionSummaryResponse;
import com.mentormarketplace.mentor.assessment.dto.RecordIntegrityEventRequest;
import com.mentormarketplace.mentor.assessment.dto.SaveAttemptAnswersRequest;
import com.mentormarketplace.mentor.assessment.dto.SubmitAttemptRequest;
import com.mentormarketplace.mentor.assessment.dto.TerminateAttemptRequest;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.service.MentorAssessmentService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/mentors/me/assessments")
public class MentorAssessmentController {

    private final MentorAssessmentService mentorAssessmentService;

    public MentorAssessmentController(MentorAssessmentService mentorAssessmentService) {
        this.mentorAssessmentService = mentorAssessmentService;
    }

    @GetMapping("/{assessmentType}")
    public ResponseEntity<AssessmentSessionSummaryResponse> getSummary(
            @PathVariable AssessmentType assessmentType
    ) {
        return ResponseEntity.ok(mentorAssessmentService.getSessionSummary(currentUserId(), assessmentType));
    }

    @GetMapping("/{assessmentType}/attempt/current")
    public ResponseEntity<AssessmentAttemptResponse> getCurrent(
            @PathVariable AssessmentType assessmentType
    ) {
        return ResponseEntity.ok(mentorAssessmentService.getCurrentAttempt(currentUserId(), assessmentType));
    }

    @PostMapping("/{assessmentType}/attempts")
    public ResponseEntity<AssessmentAttemptResponse> startAttempt(
            @PathVariable AssessmentType assessmentType
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mentorAssessmentService.startAttempt(currentUserId(), assessmentType));
    }

    @PostMapping("/attempts/{attemptId}/submit")
    public ResponseEntity<AssessmentAttemptResponse> submit(
            @PathVariable UUID attemptId,
            @Valid @RequestBody SubmitAttemptRequest request
    ) {
        return ResponseEntity.ok(mentorAssessmentService.submitAttempt(currentUserId(), attemptId, request));
    }

    @PostMapping("/attempts/{attemptId}/terminate")
    public ResponseEntity<AssessmentAttemptResponse> terminate(
            @PathVariable UUID attemptId,
            @Valid @RequestBody TerminateAttemptRequest request
    ) {
        return ResponseEntity.ok(mentorAssessmentService.terminateAttempt(currentUserId(), attemptId, request));
    }

    @PutMapping("/attempts/{attemptId}/answers")
    public ResponseEntity<AssessmentAttemptResponse> saveAnswers(
            @PathVariable UUID attemptId,
            @Valid @RequestBody SaveAttemptAnswersRequest request
    ) {
        return ResponseEntity.ok(mentorAssessmentService.saveAnswers(currentUserId(), attemptId, request));
    }

    /** Marks that the mentor has entered the quiz UI (setup complete). */
    @PostMapping("/attempts/{attemptId}/enter")
    public ResponseEntity<AssessmentAttemptResponse> confirmQuizEntered(
            @PathVariable UUID attemptId
    ) {
        return ResponseEntity.ok(mentorAssessmentService.confirmQuizEntered(currentUserId(), attemptId));
    }

    /**
     * Records metadata-only integrity events (no frames/media).
     * Counts are admin-only; this endpoint does not return integrity summaries to the mentor.
     */
    @PostMapping("/attempts/{attemptId}/integrity-events")
    public ResponseEntity<Void> recordIntegrityEvent(
            @PathVariable UUID attemptId,
            @Valid @RequestBody RecordIntegrityEventRequest request
    ) {
        mentorAssessmentService.recordIntegrityEvent(currentUserId(), attemptId, request);
        return ResponseEntity.accepted().build();
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UUID id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return id;
    }
}
