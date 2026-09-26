package com.mentormarketplace.mentor.assessment.service;

import com.mentormarketplace.mentor.assessment.dto.AssessmentAttemptResponse;
import com.mentormarketplace.mentor.assessment.dto.AssessmentSessionSummaryResponse;
import com.mentormarketplace.mentor.assessment.dto.RecordIntegrityEventRequest;
import com.mentormarketplace.mentor.assessment.dto.SaveAttemptAnswersRequest;
import com.mentormarketplace.mentor.assessment.dto.SubmitAttemptRequest;
import com.mentormarketplace.mentor.assessment.dto.TerminateAttemptRequest;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import java.util.UUID;

public interface MentorAssessmentService {

    AssessmentSessionSummaryResponse getSessionSummary(UUID userId, AssessmentType type);

    AssessmentAttemptResponse getCurrentAttempt(UUID userId, AssessmentType type);

    AssessmentAttemptResponse startAttempt(UUID userId, AssessmentType type);

    AssessmentAttemptResponse submitAttempt(UUID userId, UUID attemptId, SubmitAttemptRequest request);

    AssessmentAttemptResponse terminateAttempt(UUID userId, UUID attemptId, TerminateAttemptRequest request);

    AssessmentAttemptResponse saveAnswers(UUID userId, UUID attemptId, SaveAttemptAnswersRequest request);

    AssessmentAttemptResponse confirmQuizEntered(UUID userId, UUID attemptId);

    void recordIntegrityEvent(UUID userId, UUID attemptId, RecordIntegrityEventRequest request);
}
