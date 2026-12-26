package com.mentormarketplace.quiz;

import com.mentormarketplace.questionbank.Difficulty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class QuizDtos {

    private QuizDtos() {}

    /**
     * @param available false until the admin has approved some multiple-choice questions
     * @param unlocked  whether this student has paid classes that include quizzes
     */
    public record Access(boolean available, boolean unlocked) {}

    /** @param topics how the student did in recent quizzes, weakest first */
    public record Overview(List<Place> places, List<Summary> recent, List<TopicResult> topics) {}

    /** How many questions there are to practise in one topic at one difficulty. */
    public record Place(String subject, String grade, String chapter, String topic, Difficulty difficulty, long total) {}

    public record Summary(
            Long id, String subject, String grade, String chapter, String topic, Difficulty difficulty,
            Integer score, int total, Instant createdAt) {
        static Summary from(Quiz quiz) {
            return new Summary(quiz.getId(), quiz.getSubject(), quiz.getGrade(), quiz.getChapter(), quiz.getTopic(),
                    quiz.getDifficulty(), quiz.getScore(), quiz.getItems().size(), quiz.getCreatedAt());
        }
    }

    public record TopicResult(String subject, String grade, String chapter, String topic, int right, int total) {}

    public record QuizView(Summary summary, List<Item> items) {
        static QuizView from(Quiz quiz) {
            return new QuizView(Summary.from(quiz),
                    quiz.getItems().stream().map(i -> Item.from(i, quiz.isFinished())).toList());
        }
    }

    /**
     * @param severalCorrect whether more than one option must be picked
     * @param correctOptions null until the quiz is finished, and so are chosen, right and explanation
     */
    public record Item(
            String chapter, String topic, Difficulty difficulty, String text, List<String> options,
            boolean severalCorrect, List<Integer> correctOptions, List<Integer> chosen, Boolean right,
            String explanation) {
        static Item from(QuizItem i, boolean finished) {
            return new Item(i.chapter(), i.topic(), i.difficulty(), i.text(), i.options(),
                    i.correctOptions().size() > 1,
                    finished ? i.correctOptions() : null,
                    finished ? i.chosen() : null,
                    finished ? i.right() : null,
                    finished ? i.explanation() : null);
        }
    }

    /** Leave chapter, topic or difficulty out for a mix. */
    public record StartRequest(
            @NotNull @Size(max = 120) String subject,
            @NotNull @Size(max = 120) String grade,
            @Size(max = 200) String chapter,
            @Size(max = 200) String topic,
            Difficulty difficulty,
            @Min(1) @Max(30) int size
    ) {}

    /** @param answers the picked option positions for each question, in quiz order */
    public record FinishRequest(
            @NotNull @Size(max = 30) List<@NotNull @Size(max = 10) List<@NotNull Integer>> answers) {}
}
