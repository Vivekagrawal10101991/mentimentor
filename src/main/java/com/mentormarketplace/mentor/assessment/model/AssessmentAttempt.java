package com.mentormarketplace.mentor.assessment.model;

import com.mentormarketplace.mentor.model.Mentor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(
        name = "mentor_assessment_attempts",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_mentor_assessment_attempt_number",
                columnNames = {"mentor_id", "assessment_type", "attempt_number"}
        )
)
public class AssessmentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mentor_id", nullable = false)
    private Mentor mentor;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_type", nullable = false, length = 24)
    private AssessmentType assessmentType;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AssessmentAttemptStatus status = AssessmentAttemptStatus.ACTIVE;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "terminated_at")
    private Instant terminatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "termination_reason", length = 40)
    private AssessmentTerminationReason terminationReason;

    @Column(precision = 5, scale = 2)
    private BigDecimal score;

    @Column(precision = 3, scale = 2)
    private BigDecimal rating;

    /** Optional JSON blob of in-progress answers for refresh recovery. */
    @Column(name = "answers_json", columnDefinition = "TEXT")
    private String answersJson;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    /**
     * Set when the mentor actually enters the quiz UI after setup.
     * Attempts that expire/terminate without this are treated as unused setup (VOIDED).
     */
    @Column(name = "quiz_entered_at")
    private Instant quizEnteredAt;

    /** Admin-only integrity counters — never exposed on mentor/learner APIs. */
    @Column(name = "warning_count", nullable = false)
    private int warningCount = 0;

    @Column(name = "face_not_detected_count", nullable = false)
    private int faceNotDetectedCount = 0;

    @Column(name = "head_turn_count", nullable = false)
    private int headTurnCount = 0;

    @Column(name = "visibility_warning_count", nullable = false)
    private int visibilityWarningCount = 0;

    @Column(name = "fullscreen_exit_count", nullable = false)
    private int fullscreenExitCount = 0;

    @Column(name = "total_attention_warning_duration_ms", nullable = false)
    private long totalAttentionWarningDurationMs = 0L;

    @Column(name = "first_warning_at")
    private Instant firstWarningAt;

    @Column(name = "last_warning_at")
    private Instant lastWarningAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "integrity_review_flag", nullable = false, length = 16)
    private AssessmentIntegrityReviewFlag integrityReviewFlag = AssessmentIntegrityReviewFlag.NORMAL;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public Mentor getMentor() {
        return mentor;
    }

    public void setMentor(Mentor mentor) {
        this.mentor = mentor;
    }

    public AssessmentType getAssessmentType() {
        return assessmentType;
    }

    public void setAssessmentType(AssessmentType assessmentType) {
        this.assessmentType = assessmentType;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public void setAttemptNumber(int attemptNumber) {
        this.attemptNumber = attemptNumber;
    }

    public AssessmentAttemptStatus getStatus() {
        return status;
    }

    public void setStatus(AssessmentAttemptStatus status) {
        this.status = status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Instant getTerminatedAt() {
        return terminatedAt;
    }

    public void setTerminatedAt(Instant terminatedAt) {
        this.terminatedAt = terminatedAt;
    }

    public AssessmentTerminationReason getTerminationReason() {
        return terminationReason;
    }

    public void setTerminationReason(AssessmentTerminationReason terminationReason) {
        this.terminationReason = terminationReason;
    }

    public BigDecimal getScore() {
        return score;
    }

    public void setScore(BigDecimal score) {
        this.score = score;
    }

    public BigDecimal getRating() {
        return rating;
    }

    public void setRating(BigDecimal rating) {
        this.rating = rating;
    }

    public String getAnswersJson() {
        return answersJson;
    }

    public void setAnswersJson(String answersJson) {
        this.answersJson = answersJson;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Instant getQuizEnteredAt() {
        return quizEnteredAt;
    }

    public void setQuizEnteredAt(Instant quizEnteredAt) {
        this.quizEnteredAt = quizEnteredAt;
    }

    public int getWarningCount() {
        return warningCount;
    }

    public void setWarningCount(int warningCount) {
        this.warningCount = warningCount;
    }

    public int getFaceNotDetectedCount() {
        return faceNotDetectedCount;
    }

    public void setFaceNotDetectedCount(int faceNotDetectedCount) {
        this.faceNotDetectedCount = faceNotDetectedCount;
    }

    public int getHeadTurnCount() {
        return headTurnCount;
    }

    public void setHeadTurnCount(int headTurnCount) {
        this.headTurnCount = headTurnCount;
    }

    public int getVisibilityWarningCount() {
        return visibilityWarningCount;
    }

    public void setVisibilityWarningCount(int visibilityWarningCount) {
        this.visibilityWarningCount = visibilityWarningCount;
    }

    public int getFullscreenExitCount() {
        return fullscreenExitCount;
    }

    public void setFullscreenExitCount(int fullscreenExitCount) {
        this.fullscreenExitCount = fullscreenExitCount;
    }

    public long getTotalAttentionWarningDurationMs() {
        return totalAttentionWarningDurationMs;
    }

    public void setTotalAttentionWarningDurationMs(long totalAttentionWarningDurationMs) {
        this.totalAttentionWarningDurationMs = totalAttentionWarningDurationMs;
    }

    public Instant getFirstWarningAt() {
        return firstWarningAt;
    }

    public void setFirstWarningAt(Instant firstWarningAt) {
        this.firstWarningAt = firstWarningAt;
    }

    public Instant getLastWarningAt() {
        return lastWarningAt;
    }

    public void setLastWarningAt(Instant lastWarningAt) {
        this.lastWarningAt = lastWarningAt;
    }

    public AssessmentIntegrityReviewFlag getIntegrityReviewFlag() {
        return integrityReviewFlag;
    }

    public void setIntegrityReviewFlag(AssessmentIntegrityReviewFlag integrityReviewFlag) {
        this.integrityReviewFlag = integrityReviewFlag;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
