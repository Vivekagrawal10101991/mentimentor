package com.mentormarketplace.quiz;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    List<Quiz> findByUser_IdOrderByIdDesc(UUID userId, Limit limit);

    Optional<Quiz> findByIdAndUser_Id(Long id, UUID userId);

    /** Locked, so that pressing "Finish" twice marks the quiz once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Quiz q where q.id = :id and q.user.id = :userId")
    Optional<Quiz> findForMarking(Long id, UUID userId);

    long countByUser_IdAndCreatedAtAfter(UUID userId, Instant since);
}
