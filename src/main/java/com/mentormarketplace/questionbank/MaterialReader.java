package com.mentormarketplace.questionbank;

import com.mentormarketplace.questionbank.QuestionExtractor.ExtractorUnavailableException;
import com.mentormarketplace.questionbank.QuestionExtractor.PageBatch;
import com.mentormarketplace.questionbank.QuestionExtractor.UnreadablePagesException;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * Reads queued PDFs a few pages at a time in the background. Progress is saved after every step, so a
 * restart carries on where it stopped. Has its own thread so that it never delays class reminders.
 */
@Component
public class MaterialReader {

    private static final Logger log = LoggerFactory.getLogger(MaterialReader.class);

    static final int PAGES_AT_A_TIME = 4;
    static final int MAX_TRIES = 4;
    private static final int LABELS = 150;

    private final StudyMaterialRepository materials;
    private final BankQuestionRepository questions;
    private final PdfPages pdfPages;
    private final QuestionExtractor extractor;
    private final QuestionSaver saver;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("question-bank").daemon().factory());

    private int failures;
    private long pauseUntil;

    public MaterialReader(
            StudyMaterialRepository materials,
            BankQuestionRepository questions,
            PdfPages pdfPages,
            QuestionExtractor extractor,
            QuestionSaver saver
    ) {
        this.materials = materials;
        this.questions = questions;
        this.pdfPages = pdfPages;
        this.extractor = extractor;
        this.saver = saver;
    }

    @PostConstruct
    void start() {
        if (extractor.isReady()) {
            worker.scheduleWithFixedDelay(this::readQueue, 5, 3, TimeUnit.SECONDS);
        }
    }

    @PreDestroy
    void stop() {
        worker.shutdownNow();
    }

    private void readQueue() {
        try {
            while (!Thread.currentThread().isInterrupted() && System.nanoTime() >= pauseUntil && readNextPages()) {
                // Keep going until the queue is empty or the AI needs a break.
            }
        } catch (RuntimeException e) {
            // An exception here would silently end the schedule.
            log.error("Question bank reader stopped for now", e);
            pauseUntil = System.nanoTime() + TimeUnit.MINUTES.toNanos(1);
        }
    }

    /** @return false when nothing is queued */
    boolean readNextPages() {
        StudyMaterial material = materials.findFirstByStatusOrderByQueuedAtAsc(MaterialStatus.QUEUED).orElse(null);
        if (material == null) {
            return false;
        }
        int first = material.getPagesDone() + 1;
        int pages = Math.min(PAGES_AT_A_TIME, material.getPageCount() - first + 1);
        try {
            try {
                read(material, first, pages);
            } catch (UnreadablePagesException e) {
                log.warn("PDF {} pages {}+{} unreadable: {}", material.getId(), first, pages, e.getMessage());
                readOneByOne(material, first, pages);
            }
            failures = 0;
        } catch (ExtractorUnavailableException e) {
            failures++;
            log.warn("PDF {} page {} not read, try {}", material.getId(), first, failures, e);
            if (e.isTemporary() && failures < MAX_TRIES) {
                pauseUntil = System.nanoTime() + TimeUnit.SECONDS.toNanos(30L * failures);
            } else {
                failures = 0;
                saver.fail(material.getId(), e.getMessage());
            }
        } catch (RuntimeException e) {
            log.error("PDF {} could not be read from page {}", material.getId(), first, e);
            saver.fail(material.getId(), "Something went wrong on page " + first + ".");
        }
        return true;
    }

    private void readOneByOne(StudyMaterial material, int first, int pages) {
        for (int page = first; page < first + pages; page++) {
            try {
                if (pages == 1) {
                    throw new UnreadablePagesException("Already tried alone");
                }
                read(material, page, 1);
            } catch (UnreadablePagesException e) {
                saver.skipPage(material.getId(), page);
            }
        }
    }

    private void read(StudyMaterial material, int first, int pages) {
        int last = first + pages - 1;
        boolean hasNextPage = last < material.getPageCount();
        List<BankQuestionRepository.Label> labels = questions.findLabels(
                material.getId(), material.getSubject(), material.getGrade(), PageRequest.of(0, LABELS));
        String currentChapter = questions.findFirstByMaterialIdOrderByIdDesc(material.getId())
                .map(BankQuestion::getChapter).orElse("");
        var found = extractor.extract(new PageBatch(
                pdfPages.slice(material.getStorageKey(), first, hasNextPage ? last + 1 : last),
                first, pages, hasNextPage, material.getSubject(), material.getGrade(), currentChapter,
                labels.stream().map(l -> String.join(" > ",
                        l.getSubject(), l.getGrade(), l.getChapter(), l.getTopic(), l.getSubtopic())).toList()));
        saver.save(material.getId(), first, pages, found, labels.stream()
                .flatMap(l -> Stream.of(
                        l.getSubject(), l.getGrade(), l.getChapter(), l.getTopic(), l.getSubtopic()))
                .toList());
    }
}
