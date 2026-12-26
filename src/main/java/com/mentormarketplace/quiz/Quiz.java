package com.mentormarketplace.quiz;

import com.mentormarketplace.questionbank.Difficulty;
import com.mentormarketplace.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

/** One student's quiz. Removed with the student's account. */
@Entity
@Table(name = "student_quizzes", indexes = @Index(name = "idx_student_quizzes_user", columnList = "user_id, id"))
public class Quiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(nullable = false, length = 120)
    private String subject;

    @Column(nullable = false, length = 120)
    private String grade;

    /** Null when the quiz covers every chapter. */
    @Column(length = 200)
    private String chapter;

    /** Null when the quiz covers every topic. */
    @Column(length = 200)
    private String topic;

    /** Null for a mix. */
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Difficulty difficulty;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<QuizItem> items;

    /** Null until the quiz is finished. */
    private Integer score;

    private Instant finishedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Quiz() {}

    public Quiz(User user, String subject, String grade, String chapter, String topic, Difficulty difficulty,
            List<QuizItem> items) {
        this.user = user;
        this.subject = subject;
        this.grade = grade;
        this.chapter = chapter;
        this.topic = topic;
        this.difficulty = difficulty;
        this.items = items;
    }

    public void finish(List<QuizItem> answered) {
        items = answered;
        score = (int) answered.stream().filter(QuizItem::right).count();
        finishedAt = Instant.now();
    }

    public boolean isFinished() {
        return finishedAt != null;
    }

    public Long getId() {
        return id;
    }

    public String getSubject() {
        return subject;
    }

    public String getGrade() {
        return grade;
    }

    public String getChapter() {
        return chapter;
    }

    public String getTopic() {
        return topic;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public List<QuizItem> getItems() {
        return items;
    }

    public Integer getScore() {
        return score;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
