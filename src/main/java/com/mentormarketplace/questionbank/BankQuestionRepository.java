package com.mentormarketplace.questionbank;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BankQuestionRepository
        extends JpaRepository<BankQuestion, Long>, JpaSpecificationExecutor<BankQuestion> {

    interface Label {
        String getSubject();

        String getGrade();

        String getChapter();

        String getTopic();

        String getSubtopic();
    }

    interface PlaceCount extends Label {
        Difficulty getDifficulty();

        ReviewStatus getStatus();

        long getTotal();
    }

    interface QuizPlace {
        String getSubject();

        String getGrade();

        String getChapter();

        String getTopic();

        Difficulty getDifficulty();

        long getTotal();
    }

    interface MaterialCount {
        Long getMaterialId();

        long getTotal();
    }

    @Override
    @EntityGraph(attributePaths = "material")
    Page<BankQuestion> findAll(Specification<BankQuestion> filter, Pageable pageable);

    Optional<BankQuestion> findFirstByMaterialIdOrderByIdDesc(Long materialId);

    @Query("select q.fingerprint from BankQuestion q where q.fingerprint in :fingerprints")
    List<String> findKnownFingerprints(Collection<String> fingerprints);

    /** Names already in use, most recent first, so the AI files new questions under the same ones. */
    @Query("""
            select q.subject as subject, q.grade as grade, q.chapter as chapter, q.topic as topic,
                   q.subtopic as subtopic
            from BankQuestion q
            where q.status <> com.mentormarketplace.questionbank.ReviewStatus.REJECTED
              and (q.material.id = :materialId or (q.subject = :subject and q.grade = :grade))
            group by q.subject, q.grade, q.chapter, q.topic, q.subtopic
            order by max(q.id) desc
            """)
    List<Label> findLabels(Long materialId, String subject, String grade, Pageable pageable);

    @Query("""
            select q.subject as subject, q.grade as grade, q.chapter as chapter, q.topic as topic,
                   q.subtopic as subtopic, q.difficulty as difficulty, q.status as status, count(q) as total
            from BankQuestion q
            group by q.subject, q.grade, q.chapter, q.topic, q.subtopic, q.difficulty, q.status
            """)
    List<PlaceCount> countByPlace();

    /** Quizzes use approved multiple-choice questions only, because the site can mark those itself. */
    @Query("""
            select count(q) > 0 from BankQuestion q
            where q.status = com.mentormarketplace.questionbank.ReviewStatus.APPROVED
              and q.type = com.mentormarketplace.questionbank.QuestionType.MULTIPLE_CHOICE
            """)
    boolean hasQuizQuestions();

    @Query("""
            select q.subject as subject, q.grade as grade, q.chapter as chapter, q.topic as topic,
                   q.difficulty as difficulty, count(q) as total
            from BankQuestion q
            where q.status = com.mentormarketplace.questionbank.ReviewStatus.APPROVED
              and q.type = com.mentormarketplace.questionbank.QuestionType.MULTIPLE_CHOICE
            group by q.subject, q.grade, q.chapter, q.topic, q.difficulty
            """)
    List<QuizPlace> countQuizQuestions();

    /** A null chapter, topic or difficulty means any. */
    @Query("""
            select q.id from BankQuestion q
            where q.status = com.mentormarketplace.questionbank.ReviewStatus.APPROVED
              and q.type = com.mentormarketplace.questionbank.QuestionType.MULTIPLE_CHOICE
              and q.subject = :subject and q.grade = :grade
              and (cast(:chapter as string) is null or q.chapter = :chapter)
              and (cast(:topic as string) is null or q.topic = :topic)
              and (cast(:difficulty as string) is null or q.difficulty = :difficulty)
            """)
    List<Long> findQuizQuestionIds(
            String subject, String grade, String chapter, String topic, Difficulty difficulty);

    @Query("select q.material.id as materialId, count(q) as total from BankQuestion q "
            + "where q.material.id in :materialIds group by q.material.id")
    List<MaterialCount> countByMaterial(Collection<Long> materialIds);

    @Modifying
    @Query("delete from BankQuestion q where q.material.id = :materialId "
            + "and q.status <> com.mentormarketplace.questionbank.ReviewStatus.APPROVED")
    int deleteUnapproved(Long materialId);
}
