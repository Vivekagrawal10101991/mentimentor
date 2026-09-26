package com.mentormarketplace.mentor.assessment.service;

import com.mentormarketplace.mentor.assessment.dto.RecordIntegrityEventRequest;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttempt;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEventType;
import java.util.UUID;

/**
 * Integrity recording used by the mentor assessment flow.
 * Kept as an interface so unit tests can stub it (admin analytics stay on the impl).
 */
public interface AssessmentIntegrityRecorder {

    void recordEventForMentor(UUID userId, UUID attemptId, RecordIntegrityEventRequest request);

    void recordTerminationSignal(AssessmentAttempt attempt, AssessmentIntegrityEventType type);
}
