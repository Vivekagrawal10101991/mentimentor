package com.mentormarketplace.questionbank;

import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.questionbank.QuestionBankDtos.ImportResult;
import com.mentormarketplace.questionbank.QuestionBankDtos.RowProblem;
import com.mentormarketplace.questionbank.QuestionSheet.Column;
import com.mentormarketplace.questionbank.QuestionSheet.SheetRow;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Adds questions an admin typed into Excel. Good rows are saved even when others have problems, and
 * questions already in the bank are left out, so a corrected sheet can simply be uploaded again.
 */
@Service
public class QuestionSheetImporter {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_TEXT = 10_000;
    private static final int MAX_OPTION = 2_000;

    private final BankQuestionRepository questions;
    private final AdminAuditService audit;

    public QuestionSheetImporter(BankQuestionRepository questions, AdminAuditService audit) {
        this.questions = questions;
        this.audit = audit;
    }

    @Transactional
    public ImportResult importSheet(MultipartFile file, boolean approve, AdminActor actor, String ip) {
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("This file is larger than 5 MB. Split it into smaller sheets");
        }
        List<SheetRow> rows;
        try (InputStream in = file.getInputStream()) {
            rows = QuestionSheet.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (rows.isEmpty()) {
            throw new BadRequestException("There are no questions on the first sheet");
        }

        Map<String, String> spelling = spellingInUse();
        List<RowProblem> problems = new ArrayList<>();
        Map<String, BankQuestion> found = new LinkedHashMap<>();
        int repeated = 0;
        for (SheetRow row : rows) {
            String problem = problemWith(row);
            if (problem != null) {
                problems.add(new RowProblem(row.number(), problem));
                continue;
            }
            String fingerprint = QuestionSaver.fingerprint(row.get(Column.QUESTION), options(row));
            if (found.containsKey(fingerprint)) {
                repeated++;
            } else {
                found.put(fingerprint, toQuestion(row, fingerprint, spelling, approve));
            }
        }

        Set<String> known = found.isEmpty()
                ? Set.of()
                : new HashSet<>(questions.findKnownFingerprints(found.keySet()));
        found.keySet().removeAll(known);
        try {
            questions.saveAll(found.values());
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Someone else is adding the same questions. Please upload the file again");
        }
        if (!found.isEmpty()) {
            audit.record(actor.id(), actor.username(), "QUESTIONS_IMPORTED", "QUESTION_BANK", "excel", null,
                    found.size() + (approve ? " approved" : " to review"), null, ip);
        }
        return new ImportResult(found.size(), known.size() + repeated, problems);
    }

    private static String problemWith(SheetRow row) {
        if (row.problem() != null) {
            return row.problem();
        }
        for (Column column : List.of(Column.QUESTION, Column.SUBJECT, Column.CHAPTER, Column.DIFFICULTY)) {
            if (row.get(column).isEmpty()) {
                return column.title + " is empty";
            }
        }
        if (difficulty(row) == null) {
            return "Difficulty must be Easy, Medium or Hard";
        }
        for (Column column : Column.values()) {
            int max = switch (column) {
                case SUBJECT, GRADE -> 120;
                case CHAPTER, TOPIC, SUBTOPIC -> 200;
                case QUESTION, ANSWER, EXPLANATION -> MAX_TEXT;
                default -> MAX_OPTION;
            };
            if (row.get(column).length() > max) {
                return column.title + " is longer than " + max + " characters";
            }
        }
        List<String> options = options(row);
        String correct = row.get(Column.CORRECT);
        if (options.isEmpty()) {
            if (!correct.isEmpty()) {
                return "Correct option is filled in, but there are no options";
            }
            return row.get(Column.ANSWER).isEmpty() ? "Add options, or a written answer" : null;
        }
        if (options.contains("")) {
            return "Fill the options in order, without leaving one empty";
        }
        if (options.size() < 2) {
            return "Add at least two options";
        }
        List<Integer> letters = QuestionSheet.letters(correct);
        if (letters == null) {
            return "Correct option must be a letter such as B, or A, C for more than one";
        }
        if (letters.getLast() >= options.size()) {
            return "Correct option points to an option that is empty";
        }
        return null;
    }

    private static BankQuestion toQuestion(
            SheetRow row, String fingerprint, Map<String, String> spelling, boolean approve) {
        BankQuestion q = new BankQuestion(null, 0, fingerprint);
        List<String> options = options(row);
        q.setSubject(QuestionSaver.name(row.get(Column.SUBJECT), 120, spelling));
        q.setGrade(QuestionSaver.name(row.get(Column.GRADE), 120, spelling));
        q.setChapter(QuestionSaver.name(row.get(Column.CHAPTER), 200, spelling));
        q.setTopic(QuestionSaver.name(row.get(Column.TOPIC), 200, spelling));
        q.setSubtopic(QuestionSaver.name(row.get(Column.SUBTOPIC), 200, spelling));
        q.setDifficulty(difficulty(row));
        q.setText(row.get(Column.QUESTION));
        q.setExplanation(row.get(Column.EXPLANATION));
        q.setAnswer(row.get(Column.ANSWER));
        q.setAnswerSource(AnswerSource.ADMIN);
        if (options.isEmpty()) {
            q.setType(QuestionType.SHORT_ANSWER);
        } else {
            q.setType(QuestionType.MULTIPLE_CHOICE);
            q.setOptions(options);
            q.setCorrectOptions(QuestionSheet.letters(row.get(Column.CORRECT)));
        }
        q.setStatus(approve ? ReviewStatus.APPROVED : ReviewStatus.DRAFT);
        return q;
    }

    /** Up to the last one filled in, so a gap shows as an empty option. */
    private static List<String> options(SheetRow row) {
        List<String> all = Column.OPTIONS.stream().map(row::get).toList();
        int count = all.size();
        while (count > 0 && all.get(count - 1).isEmpty()) {
            count--;
        }
        return List.copyOf(all.subList(0, count));
    }

    private static Difficulty difficulty(SheetRow row) {
        try {
            return Difficulty.valueOf(row.get(Column.DIFFICULTY).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private Map<String, String> spellingInUse() {
        Map<String, String> spelling = new HashMap<>();
        questions.countByPlace().stream()
                .flatMap(p -> Stream.of(p.getSubject(), p.getGrade(), p.getChapter(), p.getTopic(), p.getSubtopic()))
                .forEach(name -> spelling.putIfAbsent(name.toLowerCase(Locale.ROOT), name));
        return spelling;
    }
}
