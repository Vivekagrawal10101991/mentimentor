package com.mentormarketplace.questionbank;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

/** A PDF uploaded by an admin and how far the AI has read it. */
@Entity
@Table(name = "study_materials")
public class StudyMaterial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(nullable = false, length = 255)
    private String fileName;

    @Column(nullable = false, length = 128)
    private String storageKey;

    @Column(nullable = false, unique = true, length = 64)
    private String sha256;

    /** Blank when the AI should work it out, for example for a mixed exam paper. */
    @Column(nullable = false, length = 120)
    private String subject;

    @Column(nullable = false, length = 120)
    private String grade;

    @Column(nullable = false)
    private int pageCount;

    @Column(nullable = false)
    private int pagesDone;

    /** Pages the AI could not read, such as "12, 40". */
    @Column(nullable = false, columnDefinition = "text")
    private String skippedPages = "";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MaterialStatus status = MaterialStatus.WAITING;

    @Column(length = 300)
    private String problem;

    private Instant queuedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected StudyMaterial() {}

    public StudyMaterial(
            String fileName, String storageKey, String sha256, String subject, String grade, int pageCount) {
        this.fileName = fileName;
        this.storageKey = storageKey;
        this.sha256 = sha256;
        this.subject = subject;
        this.grade = grade;
        this.pageCount = pageCount;
    }

    public void queue() {
        status = MaterialStatus.QUEUED;
        problem = null;
        queuedAt = Instant.now();
    }

    public void stop() {
        status = MaterialStatus.WAITING;
    }

    public void fail(String reason) {
        status = MaterialStatus.FAILED;
        problem = reason;
    }

    public void pagesRead(int upTo) {
        pagesDone = upTo;
        if (pagesDone >= pageCount) {
            status = MaterialStatus.DONE;
        }
    }

    public void skipPage(int page) {
        skippedPages = skippedPages.isEmpty() ? String.valueOf(page) : skippedPages + ", " + page;
        pagesRead(page);
    }

    public Long getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getSubject() {
        return subject;
    }

    public String getGrade() {
        return grade;
    }

    public int getPageCount() {
        return pageCount;
    }

    public int getPagesDone() {
        return pagesDone;
    }

    public String getSkippedPages() {
        return skippedPages;
    }

    public MaterialStatus getStatus() {
        return status;
    }

    public String getProblem() {
        return problem;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
