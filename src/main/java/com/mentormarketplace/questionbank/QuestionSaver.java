package com.mentormarketplace.questionbank;

import com.mentormarketplace.questionbank.QuestionExtractor.FoundQuestion;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saves what was found on some pages together with how far the PDF has been read. */
@Service
public class QuestionSaver {

    private final StudyMaterialRepository materials;
    private final BankQuestionRepository questions;

    public QuestionSaver(StudyMaterialRepository materials, BankQuestionRepository questions) {
        this.materials = materials;
        this.questions = questions;
    }

    @Transactional
    public void save(Long materialId, int firstPage, int pages, List<FoundQuestion> found, List<String> knownNames) {
        StudyMaterial material = unreadFrom(materialId, firstPage);
        if (material == null) {
            return;
        }
        Map<String, String> spelling = new HashMap<>();
        knownNames.forEach(name -> spelling.putIfAbsent(name.toLowerCase(Locale.ROOT), name));

        List<BankQuestion> fresh = new ArrayList<>();
        Map<String, FoundQuestion> byFingerprint = new LinkedHashMap<>();
        for (FoundQuestion q : found) {
            if (!clean(q.text()).isEmpty() && q.page() <= pages) {
                byFingerprint.putIfAbsent(fingerprint(q.text(), q.options()), q);
            }
        }
        Set<String> known = byFingerprint.isEmpty()
                ? Set.of()
                : new HashSet<>(questions.findKnownFingerprints(byFingerprint.keySet()));
        byFingerprint.forEach((fingerprint, q) -> {
            if (!known.contains(fingerprint)) {
                fresh.add(toQuestion(material, firstPage, q, fingerprint, spelling));
            }
        });
        questions.saveAll(fresh);
        material.pagesRead(firstPage + pages - 1);
    }

    @Transactional
    public void skipPage(Long materialId, int page) {
        StudyMaterial material = unreadFrom(materialId, page);
        if (material != null) {
            material.skipPage(page);
        }
    }

    @Transactional
    public void fail(Long materialId, String reason) {
        materials.findById(materialId)
                .filter(m -> m.getStatus() == MaterialStatus.QUEUED)
                .ifPresent(m -> m.fail(reason));
    }

    /** Null when the PDF was deleted meanwhile. A stopped PDF still keeps the pages already paid for. */
    private StudyMaterial unreadFrom(Long materialId, int firstPage) {
        return materials.findById(materialId).filter(m -> m.getPagesDone() == firstPage - 1).orElse(null);
    }

    private static BankQuestion toQuestion(
            StudyMaterial material, int firstPage, FoundQuestion q, String fingerprint, Map<String, String> spelling) {
        BankQuestion question = new BankQuestion(material, firstPage - 1 + Math.max(1, q.page()), fingerprint);
        question.setSubject(name(material.getSubject().isBlank() ? q.subject() : material.getSubject(), 120, spelling));
        question.setGrade(name(material.getGrade().isBlank() ? q.grade() : material.getGrade(), 120, spelling));
        question.setChapter(name(q.chapter(), 200, spelling));
        question.setTopic(name(q.topic(), 200, spelling));
        question.setSubtopic(name(q.subtopic(), 200, spelling));
        question.setDifficulty(q.difficulty() == null ? Difficulty.MEDIUM : q.difficulty());
        question.setText(clean(q.text()));
        question.setAnswer(clean(q.answer()));
        question.setExplanation(clean(q.explanation()));
        question.setAnswerSource(q.answerPrinted() ? AnswerSource.DOCUMENT : AnswerSource.AI);
        question.setNeedsFigure(q.needsFigure());
        question.setType(q.type() == null ? QuestionType.LONG_ANSWER : q.type());
        if (question.getType() == QuestionType.MULTIPLE_CHOICE) {
            List<String> options = q.options() == null ? List.of() : q.options().stream().map(QuestionSaver::clean).toList();
            question.setOptions(options);
            question.setCorrectOptions(q.correctOptions() == null ? List.of() : q.correctOptions().stream()
                    .filter(n -> n != null && n >= 1 && n <= options.size())
                    .map(n -> n - 1).distinct().sorted().toList());
        }
        return question;
    }

    /** Reuses the first spelling seen, so "light" and "Light" stay one chapter. */
    static String name(String value, int max, Map<String, String> spelling) {
        String name = clean(value).replaceAll("\\s+", " ");
        name = name.length() > max ? name.substring(0, max).strip() : name;
        String first = spelling.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
        return first == null ? name : first;
    }

    /** PostgreSQL cannot store the zero character, which some PDFs contain. */
    static String clean(String value) {
        return value == null ? "" : value.replace("\u0000", "").strip();
    }

    static String fingerprint(String text, List<String> options) {
        String all = text + "|" + (options == null ? "" : String.join("|", options));
        String same = all.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(same.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
