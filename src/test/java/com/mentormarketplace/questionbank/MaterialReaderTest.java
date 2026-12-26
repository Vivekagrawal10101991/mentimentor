package com.mentormarketplace.questionbank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mentormarketplace.questionbank.QuestionExtractor.ExtractorUnavailableException;
import com.mentormarketplace.questionbank.QuestionExtractor.FoundQuestion;
import com.mentormarketplace.questionbank.QuestionExtractor.PageBatch;
import com.mentormarketplace.questionbank.QuestionExtractor.UnreadablePagesException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MaterialReaderTest {

    private final StudyMaterialRepository materials = mock(StudyMaterialRepository.class);
    private final BankQuestionRepository questions = mock(BankQuestionRepository.class);
    private final PdfPages pdfPages = mock(PdfPages.class);
    private final List<PageBatch> asked = new ArrayList<>();
    private final List<BankQuestion> saved = new ArrayList<>();
    private final StudyMaterial material = new StudyMaterial("book.pdf", "key", "hash", "Maths", "", 6);
    private Function<PageBatch, List<FoundQuestion>> ai = batch -> List.of();
    private MaterialReader reader;

    @BeforeEach
    void setUp() {
        when(materials.findFirstByStatusOrderByQueuedAtAsc(MaterialStatus.QUEUED)).thenAnswer(
                i -> Optional.of(material).filter(m -> m.getStatus() == MaterialStatus.QUEUED));
        when(materials.findById(any())).thenReturn(Optional.of(material));
        when(pdfPages.slice(any(), anyInt(), anyInt())).thenReturn(new byte[0]);
        when(questions.saveAll(any())).thenAnswer(i -> {
            i.<Iterable<BankQuestion>>getArgument(0).forEach(saved::add);
            return saved;
        });
        reader = new MaterialReader(materials, questions, pdfPages, new QuestionExtractor() {
            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public List<FoundQuestion> extract(PageBatch batch) {
                asked.add(batch);
                return ai.apply(batch);
            }
        }, new QuestionSaver(materials, questions));
        material.queue();
    }

    @Test
    void readsAFewPagesAtATimeUntilDone() {
        ai = batch -> List.of(question(2, "Question " + batch.firstPage()), question(batch.pages() + 1, "Next batch"));

        assertTrue(reader.readNextPages());
        assertTrue(reader.readNextPages());
        assertFalse(reader.readNextPages());

        assertEquals(List.of(1, 5), asked.stream().map(PageBatch::firstPage).toList());
        assertEquals(List.of(true, false), asked.stream().map(PageBatch::hasNextPage).toList());
        assertEquals(MaterialStatus.DONE, material.getStatus());
        assertEquals(List.of("Question 1", "Question 5"), saved.stream().map(BankQuestion::getText).toList());
        assertEquals(List.of(2, 6), saved.stream().map(BankQuestion::getSourcePage).toList());
        BankQuestion first = saved.getFirst();
        assertEquals("Maths", first.getSubject(), "the admin's subject wins");
        assertEquals("Class 9", first.getGrade());
        assertEquals(List.of(1), first.getCorrectOptions(), "stored from 0, and impossible positions dropped");
    }

    @Test
    void skipsOnlyThePageThatCannotBeRead() {
        ai = batch -> {
            if (batch.pages() > 1 || batch.firstPage() == 3) {
                throw new UnreadablePagesException("no");
            }
            return List.of(question(1, "Question " + batch.firstPage()));
        };
        reader.readNextPages();
        assertEquals(4, material.getPagesDone());
        assertEquals("3", material.getSkippedPages());
        assertEquals(3, saved.size());
    }

    @Test
    void triesAgainWhenTheAiIsBusyThenStops() {
        ai = batch -> {
            throw new ExtractorUnavailableException("The AI is busy right now.", true, null);
        };
        for (int i = 1; i < MaterialReader.MAX_TRIES; i++) {
            reader.readNextPages();
            assertEquals(MaterialStatus.QUEUED, material.getStatus());
        }
        reader.readNextPages();
        assertEquals(MaterialStatus.FAILED, material.getStatus());
        assertEquals("The AI is busy right now.", material.getProblem());
        assertEquals(0, material.getPagesDone());
    }

    @Test
    void stopsAtOnceWhenTheAccountIsRefused() {
        ai = batch -> {
            throw new ExtractorUnavailableException("Out of credit.", false, null);
        };
        reader.readNextPages();
        assertEquals(MaterialStatus.FAILED, material.getStatus());
    }

    @Test
    void savesTheSameQuestionOnce() {
        ai = batch -> List.of(question(1, "What is 2 + 2?"), question(2, "what is  2+2?"));
        reader.readNextPages();
        assertEquals(1, saved.size());
    }

    private static FoundQuestion question(int page, String text) {
        return new FoundQuestion(page, "Mathematics", "Class 9", "Numbers", "Addition", "", Difficulty.EASY,
                QuestionType.MULTIPLE_CHOICE, text, List.of("3", "4"), List.of(2, 9), "", "", false, false);
    }
}
