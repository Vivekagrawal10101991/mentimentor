package com.mentormarketplace.questionbank;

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

/** One question, filed by subject, class, chapter, topic, subtopic and difficulty. */
@Entity
@Table(name = "bank_questions", indexes = {
        @Index(name = "idx_bank_questions_place", columnList = "subject, grade, chapter, topic"),
        @Index(name = "idx_bank_questions_material", columnList = "material_id")
})
public class BankQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Empty for questions from Excel, and once the PDF it came from is deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "material_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private StudyMaterial material;

    @Column(nullable = false)
    private int sourcePage;

    /** Of the question as first found, so the same question from another PDF is not saved twice. */
    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String fingerprint;

    @Column(nullable = false, length = 120)
    private String subject;

    @Column(nullable = false, length = 120)
    private String grade;

    @Column(nullable = false, length = 200)
    private String chapter;

    @Column(nullable = false, length = 200)
    private String topic;

    @Column(nullable = false, length = 200)
    private String subtopic;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private QuestionType type;

    @Column(nullable = false, columnDefinition = "text")
    private String text;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> options = List.of();

    /** Positions in {@link #options}, starting at 0. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<Integer> correctOptions = List.of();

    @Column(nullable = false, columnDefinition = "text")
    private String answer = "";

    @Column(nullable = false, columnDefinition = "text")
    private String explanation = "";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AnswerSource answerSource;

    /** The question cannot be answered without a picture that is only in the PDF. */
    @Column(nullable = false)
    private boolean needsFigure;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReviewStatus status = ReviewStatus.DRAFT;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected BankQuestion() {}

    public BankQuestion(StudyMaterial material, int sourcePage, String fingerprint) {
        this.material = material;
        this.sourcePage = sourcePage;
        this.fingerprint = fingerprint;
    }

    /** Why students could not use this question yet, or null when it is complete. */
    public String missingForApproval() {
        if (needsFigure) {
            return "it needs a picture from the PDF";
        }
        if (type == QuestionType.MULTIPLE_CHOICE) {
            if (options.size() < 2) {
                return "it needs at least two options";
            }
            return correctOptions.isEmpty() ? "the correct option is not marked" : null;
        }
        return answer.isBlank() ? "it has no answer" : null;
    }

    public Long getId() {
        return id;
    }

    public StudyMaterial getMaterial() {
        return material;
    }

    public int getSourcePage() {
        return sourcePage;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public void setStatus(ReviewStatus status) {
        this.status = status;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
    }

    public String getChapter() {
        return chapter;
    }

    public void setChapter(String chapter) {
        this.chapter = chapter;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public String getSubtopic() {
        return subtopic;
    }

    public void setSubtopic(String subtopic) {
        this.subtopic = subtopic;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public QuestionType getType() {
        return type;
    }

    public void setType(QuestionType type) {
        this.type = type;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public List<String> getOptions() {
        return options;
    }

    public void setOptions(List<String> options) {
        this.options = options;
    }

    public List<Integer> getCorrectOptions() {
        return correctOptions;
    }

    public void setCorrectOptions(List<Integer> correctOptions) {
        this.correctOptions = correctOptions;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public AnswerSource getAnswerSource() {
        return answerSource;
    }

    public void setAnswerSource(AnswerSource answerSource) {
        this.answerSource = answerSource;
    }

    public boolean isNeedsFigure() {
        return needsFigure;
    }

    public void setNeedsFigure(boolean needsFigure) {
        this.needsFigure = needsFigure;
    }
}
