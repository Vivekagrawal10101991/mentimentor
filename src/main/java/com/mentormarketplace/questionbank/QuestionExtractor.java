package com.mentormarketplace.questionbank;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;

/** Reads questions out of PDF pages. */
public interface QuestionExtractor {

    boolean isReady();

    /**
     * @throws UnreadablePagesException when these pages gave no usable result; other pages may still work
     * @throws ExtractorUnavailableException when the AI could not be used at all
     */
    List<FoundQuestion> extract(PageBatch batch);

    /**
     * @param pdf the pages to read, plus the following page when {@code hasNextPage} is set
     * @param firstPage page number in the whole PDF
     * @param labels names already in use, one "subject > class > chapter > topic > subtopic" per entry
     */
    record PageBatch(
            byte[] pdf,
            int firstPage,
            int pages,
            boolean hasNextPage,
            String subject,
            String grade,
            String currentChapter,
            List<String> labels
    ) {
    }

    record FoundQuestions(List<FoundQuestion> questions) {
    }

    record FoundQuestion(
            @JsonPropertyDescription("Position of the page the question starts on in the attached PDF, from 1")
            int page,
            @JsonPropertyDescription("School subject, such as Physics")
            String subject,
            @JsonPropertyDescription("Class or exam, such as Class 10 or JEE Main. Empty if unclear")
            String grade,
            String chapter,
            String topic,
            @JsonPropertyDescription("Narrower than the topic. Empty if there is none")
            String subtopic,
            Difficulty difficulty,
            QuestionType type,
            @JsonPropertyDescription("The complete question without its number or options")
            String text,
            @JsonPropertyDescription("Options in order without their letters. Empty unless MULTIPLE_CHOICE")
            List<String> options,
            @JsonPropertyDescription("Positions of the correct options, from 1. Empty unless MULTIPLE_CHOICE")
            List<Integer> correctOptions,
            @JsonPropertyDescription("The answer. For MULTIPLE_CHOICE leave empty")
            String answer,
            @JsonPropertyDescription("How to get to the answer, in one to four short sentences")
            String explanation,
            @JsonPropertyDescription("True only if the answer is printed on these pages")
            boolean answerPrinted,
            @JsonPropertyDescription("True if it cannot be answered without a picture, graph or diagram")
            boolean needsFigure
    ) {
    }

    class UnreadablePagesException extends RuntimeException {
        public UnreadablePagesException(String message) {
            super(message);
        }

        public UnreadablePagesException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    class ExtractorUnavailableException extends RuntimeException {
        private final boolean temporary;

        /** @param message shown to the admin */
        public ExtractorUnavailableException(String message, boolean temporary, Throwable cause) {
            super(message, cause);
            this.temporary = temporary;
        }

        public boolean isTemporary() {
            return temporary;
        }
    }
}
