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

    List<Quiz> findByUser_IdAndFinishedAtGreaterThanEqualOrderByIdDesc(UUID userId, Instant since, Limit limit);

    /** Without the questions themselves, which can be large. */
    interface FinishedQuiz {
        Long getId();

        String getSubject();

        String getGrade();

        String getChapter();

        String getTopic();

        int getScore();

        int getTotal();

        Instant getFinishedAt();
    }

    @Query(nativeQuery = true, value = """
            select id, subject, grade, chapter, topic, score,
                   jsonb_array_length(items) as total, finished_at as "finishedAt"
            from student_quizzes
            where user_id = :userId and finished_at >= :since
            order by finished_at desc
            """)
    List<FinishedQuiz> findFinishedSince(UUID userId, Instant since);
}
