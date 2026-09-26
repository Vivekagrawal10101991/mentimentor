package com.mentormarketplace.mentor.assessment.repository;

import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentIntegrityEventRepository extends JpaRepository<AssessmentIntegrityEvent, UUID> {

    List<AssessmentIntegrityEvent> findByAttemptIdOrderByOccurredAtAsc(UUID attemptId);

    List<AssessmentIntegrityEvent> findByAttemptMentorIdOrderByOccurredAtAsc(UUID mentorId);

    void deleteByAttemptId(UUID attemptId);
}
