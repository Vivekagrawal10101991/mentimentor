package com.mentormarketplace.request.repository;

import com.mentormarketplace.request.model.LearningRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface LearningRequestRepository extends JpaRepository<LearningRequest, UUID> {

    List<LearningRequest> findByMentee_IdOrderByCreatedAtDesc(UUID menteeId);

    List<LearningRequest> findByStatusOrderByCreatedAtDesc(String status);

    List<LearningRequest> findByAssignedMentor_Id(UUID mentorId);

    @Transactional
    void deleteByMentee_Id(UUID menteeId);

    @Query("""
            select count(r) from LearningRequest r
            where r.createdAt >= :fromTs
              and r.createdAt < :toTs
            """)
    long countCreatedBetween(@Param("fromTs") Instant fromTs, @Param("toTs") Instant toTs);

    @Query("""
            select count(r) from LearningRequest r
            where upper(r.status) = upper(:status)
              and r.createdAt >= :fromTs
              and r.createdAt < :toTs
            """)
    long countByStatusCreatedBetween(
            @Param("status") String status,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );
}
