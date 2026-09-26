package com.mentormarketplace.mentor.assessment.repository;

import com.mentormarketplace.mentor.assessment.model.AssessmentAttempt;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttemptStatus;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityReviewFlag;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, UUID> {

    long countByMentorIdAndAssessmentType(UUID mentorId, AssessmentType assessmentType);

    long countByMentorIdAndAssessmentTypeAndStatusNot(
            UUID mentorId,
            AssessmentType assessmentType,
            AssessmentAttemptStatus status
    );

    Optional<AssessmentAttempt> findByIdAndMentorId(UUID id, UUID mentorId);

    @Query("""
            select a
            from AssessmentAttempt a
            where a.mentor.id = :mentorId
              and a.assessmentType = :type
              and a.status = :status
            order by a.attemptNumber desc
            """)
    List<AssessmentAttempt> findByMentorAndTypeAndStatus(
            @Param("mentorId") UUID mentorId,
            @Param("type") AssessmentType type,
            @Param("status") AssessmentAttemptStatus status
    );

    @Query("""
            select a
            from AssessmentAttempt a
            where a.mentor.id = :mentorId
              and a.assessmentType = :type
            order by a.attemptNumber desc
            """)
    List<AssessmentAttempt> findAllByMentorAndTypeOrderByAttemptDesc(
            @Param("mentorId") UUID mentorId,
            @Param("type") AssessmentType type
    );

    boolean existsByMentorIdAndAssessmentTypeAndStatus(
            UUID mentorId,
            AssessmentType assessmentType,
            AssessmentAttemptStatus status
    );

    @Query("""
            select a
            from AssessmentAttempt a
            where a.mentor.id = :mentorId
            order by a.assessmentType asc, a.attemptNumber asc
            """)
    List<AssessmentAttempt> findAllByMentorIdOrdered(@Param("mentorId") UUID mentorId);

    @Query("""
            select a
            from AssessmentAttempt a
            where (:hasType = false or a.assessmentType = :type)
              and (:hasFrom = false or a.startedAt >= :fromTs)
              and (:hasTo = false or a.startedAt <= :toTs)
              and (:hasMentor = false or a.mentor.id = :mentorId)
            """)
    List<AssessmentAttempt> findForIntegrityAnalytics(
            @Param("hasType") boolean hasType,
            @Param("type") AssessmentType type,
            @Param("hasFrom") boolean hasFrom,
            @Param("fromTs") java.time.Instant fromTs,
            @Param("hasTo") boolean hasTo,
            @Param("toTs") java.time.Instant toTs,
            @Param("hasMentor") boolean hasMentor,
            @Param("mentorId") UUID mentorId
    );

    long countByIntegrityReviewFlag(AssessmentIntegrityReviewFlag integrityReviewFlag);

    @Query(
            value = """
                    select a from AssessmentAttempt a
                    where (:integrityFlag is null or a.integrityReviewFlag = :integrityFlag)
                      and (:assessmentType is null or a.assessmentType = :assessmentType)
                      and (:mentorId is null or a.mentor.id = :mentorId)
                    """,
            countQuery = """
                    select count(a) from AssessmentAttempt a
                    where (:integrityFlag is null or a.integrityReviewFlag = :integrityFlag)
                      and (:assessmentType is null or a.assessmentType = :assessmentType)
                      and (:mentorId is null or a.mentor.id = :mentorId)
                    """
    )
    Page<AssessmentAttempt> searchAdmin(
            @Param("integrityFlag") AssessmentIntegrityReviewFlag integrityFlag,
            @Param("assessmentType") AssessmentType assessmentType,
            @Param("mentorId") UUID mentorId,
            Pageable pageable
    );
}
