package com.mentormarketplace.progress;

import com.mentormarketplace.quiz.QuizDtos;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ProgressDtos {

    private ProgressDtos() {}

    /** One student's results from {@code from} to {@code to}, both included, in India time. */
    public record Progress(LocalDate from, LocalDate to, Quizzes quizzes, Tutor tutor, Feedback feedback) {}

    /**
     * @param right  correct answers in all finished quizzes of the period, out of total
     * @param recent the latest finished quizzes, newest first
     * @param topics weakest first, from the latest quizzes of the period
     */
    public record Quizzes(int count, int right, int total, List<QuizResult> recent, List<QuizDtos.TopicResult> topics) {}

    public record QuizResult(
            Long id, String subject, String grade, String chapter, String topic, int score, int total,
            Instant finishedAt) {}

    /**
     * @param days            only days with questions, oldest first
     * @param recentQuestions newest first; gone once the student deletes the chat, unlike the counts
     */
    public record Tutor(int questions, List<TutorDay> days, List<TutorQuestion> recentQuestions) {}

    public record TutorDay(LocalDate day, int questions) {}

    public record TutorQuestion(String question, Instant askedAt) {}

    /** @param average null when no class was rated */
    public record Feedback(int count, Averages average, List<ClassResult> classes) {}

    public record Averages(
            double overall, double attention, double understanding, double participation, double homework,
            double punctuality) {}

    public record ClassResult(String mentorName, Instant classTime, FeedbackDtos.Ratings ratings, String comment) {}

    public enum PaymentState { DUE, PAID, PARTLY_REFUNDED, REFUNDED }

    /**
     * @param classCount classes in the package, or null for a single class
     * @param classTime  null for a package
     * @param date       when it was paid, or asked for if still due
     */
    public record PaymentRow(
            UUID id, Integer classCount, Instant classTime, String mentorName, BigDecimal amount,
            BigDecimal refunded, PaymentState state, Instant date) {}

    public record Receipt(String number, String studentName, String transactionId, PaymentRow payment) {}
}
