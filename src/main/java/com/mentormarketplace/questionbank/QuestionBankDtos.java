package com.mentormarketplace.questionbank;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class QuestionBankDtos {

    private QuestionBankDtos() {
    }

    /** @param waitingPages pages that would be sent to the AI if everything waiting were started */
    public record BankStatus(boolean aiReady, long waitingFiles, long waitingPages) {
    }

    public record MaterialDto(
            Long id,
            String fileName,
            String subject,
            String grade,
            int pageCount,
            int pagesDone,
            String skippedPages,
            MaterialStatus status,
            String problem,
            long questions,
            Instant createdAt
    ) {
        static MaterialDto of(StudyMaterial m, long questions) {
            return new MaterialDto(m.getId(), m.getFileName(), m.getSubject(), m.getGrade(), m.getPageCount(),
                    m.getPagesDone(), m.getSkippedPages(), m.getStatus(), m.getProblem(), questions, m.getCreatedAt());
        }
    }

    public record QuestionDto(
            Long id,
            Long materialId,
            String fileName,
            int sourcePage,
            String subject,
            String grade,
            String chapter,
            String topic,
            String subtopic,
            Difficulty difficulty,
            QuestionType type,
            String text,
            List<String> options,
            List<Integer> correctOptions,
            String answer,
            String explanation,
            AnswerSource answerSource,
            boolean needsFigure,
            ReviewStatus status,
            String missingForApproval
    ) {
        static QuestionDto of(BankQuestion q) {
            StudyMaterial m = q.getMaterial();
            return new QuestionDto(q.getId(), m == null ? null : m.getId(), m == null ? null : m.getFileName(),
                    q.getSourcePage(), q.getSubject(), q.getGrade(), q.getChapter(), q.getTopic(), q.getSubtopic(),
                    q.getDifficulty(), q.getType(), q.getText(), q.getOptions(), q.getCorrectOptions(),
                    q.getAnswer(), q.getExplanation(), q.getAnswerSource(), q.isNeedsFigure(), q.getStatus(),
                    q.missingForApproval());
        }
    }

    public record QuestionFilter(
            String subject,
            String grade,
            String chapter,
            String topic,
            String subtopic,
            Difficulty difficulty,
            ReviewStatus status,
            Long materialId,
            String search
    ) {
    }

    public record EditQuestionRequest(
            @NotBlank @Size(max = 120) String subject,
            @NotNull @Size(max = 120) String grade,
            @NotBlank @Size(max = 200) String chapter,
            @NotNull @Size(max = 200) String topic,
            @NotNull @Size(max = 200) String subtopic,
            @NotNull Difficulty difficulty,
            @NotNull QuestionType type,
            @NotBlank @Size(max = 10000) String text,
            @NotNull @Size(max = 10) List<@NotBlank @Size(max = 2000) String> options,
            @NotNull List<@NotNull Integer> correctOptions,
            @NotNull @Size(max = 10000) String answer,
            @NotNull @Size(max = 10000) String explanation,
            boolean needsFigure,
            @NotNull ReviewStatus status
    ) {
    }

    public record ReviewRequest(
            @NotEmpty @Size(max = 200) List<@NotNull Long> ids,
            @NotNull ReviewStatus status
    ) {
    }

    /**
     * @param alreadyInBank rows left out because the same question is already saved
     * @param problems      rows left out because something has to be corrected first
     */
    public record ImportResult(int added, int alreadyInBank, List<RowProblem> problems) {
    }

    public record RowProblem(int row, String problem) {
    }

    /** @param incomplete questions left as they were because something is missing */
    public record ReviewResult(int changed, int incomplete) {
    }
}
