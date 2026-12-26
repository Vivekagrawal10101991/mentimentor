package com.mentormarketplace.quiz;

import com.mentormarketplace.questionbank.Difficulty;
import java.util.List;

/**
 * A copy of the question as the student saw it, so later edits in the bank never change a result.
 *
 * @param correctOptions positions in options, from 0, in order
 * @param chosen         what the student picked, in order; empty when unanswered
 */
public record QuizItem(
        Long questionId,
        String chapter,
        String topic,
        Difficulty difficulty,
        String text,
        List<String> options,
        List<Integer> correctOptions,
        String explanation,
        List<Integer> chosen
) {
    QuizItem answered(List<Integer> options) {
        return new QuizItem(questionId, chapter, topic, difficulty, text, this.options, correctOptions,
                explanation, options.stream().distinct().sorted().toList());
    }

    /** Every correct option and nothing else. Not named isRight, or it would be saved as a field. */
    boolean right() {
        return !chosen.isEmpty() && chosen.equals(correctOptions);
    }
}
