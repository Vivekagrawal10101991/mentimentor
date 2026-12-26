package com.mentormarketplace.questionbank;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.media.MediaStorage;
import com.mentormarketplace.questionbank.QuestionBankDtos.BankStatus;
import com.mentormarketplace.questionbank.QuestionBankDtos.EditQuestionRequest;
import com.mentormarketplace.questionbank.QuestionBankDtos.MaterialDto;
import com.mentormarketplace.questionbank.QuestionBankDtos.QuestionDto;
import com.mentormarketplace.questionbank.QuestionBankDtos.QuestionFilter;
import com.mentormarketplace.questionbank.QuestionBankDtos.ReviewRequest;
import com.mentormarketplace.questionbank.QuestionBankDtos.ReviewResult;
import jakarta.persistence.criteria.Predicate;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class QuestionBankService {

    private static final int MAX_PAGE_SIZE = 100;

    private final StudyMaterialRepository materials;
    private final BankQuestionRepository questions;
    private final MediaStorage storage;
    private final PdfPages pdfPages;
    private final QuestionExtractor extractor;
    private final AdminAuditService audit;

    public QuestionBankService(
            StudyMaterialRepository materials,
            BankQuestionRepository questions,
            MediaStorage storage,
            PdfPages pdfPages,
            QuestionExtractor extractor,
            AdminAuditService audit
    ) {
        this.materials = materials;
        this.questions = questions;
        this.storage = storage;
        this.pdfPages = pdfPages;
        this.extractor = extractor;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public BankStatus status() {
        return new BankStatus(
                extractor.isReady(), materials.countByStatus(MaterialStatus.WAITING), materials.countWaitingPages());
    }

    /** Only stores the file. Nothing is sent to the AI, so uploading is always free. */
    public MaterialDto upload(MultipartFile file, String subject, String grade, AdminActor actor, String ip) {
        Path copy = null;
        String key = "study-materials/" + UUID.randomUUID() + ".pdf";
        boolean stored = false;
        try {
            copy = Files.createTempFile("upload-", ".pdf");
            String sha256 = copyAndHash(file, copy);
            if (materials.existsBySha256(sha256)) {
                throw alreadyUploaded();
            }
            int pages = pdfPages.count(copy);
            try (InputStream in = Files.newInputStream(copy)) {
                storage.store(key, in, file.getSize());
            }
            stored = true;
            StudyMaterial material = materials.saveAndFlush(new StudyMaterial(
                    displayName(file.getOriginalFilename()), key, sha256,
                    shortName(subject), shortName(grade), pages));
            stored = false;
            record(actor, ip, "STUDY_MATERIAL_UPLOADED", material);
            return MaterialDto.of(material, 0);
        } catch (DataIntegrityViolationException e) {
            throw alreadyUploaded();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            if (stored) {
                storage.delete(key);
            }
            deleteQuietly(copy);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<MaterialDto> materials(int page, int size) {
        Page<StudyMaterial> found = materials.findAll(pageRequest(page, size, Sort.by("id").descending()));
        List<Long> ids = found.map(StudyMaterial::getId).getContent();
        Map<Long, Long> counts = ids.isEmpty() ? Map.of() : questions.countByMaterial(ids).stream().collect(
                Collectors.toMap(c -> c.getMaterialId(), c -> c.getTotal()));
        return response(found, m -> MaterialDto.of(m, counts.getOrDefault(m.getId(), 0L)));
    }

    /** Starts, or carries on after a stop or a problem. From here on the AI is used and costs money. */
    @Transactional
    public void start(Long id, AdminActor actor, String ip) {
        requireAi();
        StudyMaterial material = requireMaterial(id);
        if (material.getStatus() == MaterialStatus.WAITING || material.getStatus() == MaterialStatus.FAILED) {
            material.queue();
            record(actor, ip, "STUDY_MATERIAL_STARTED", material);
        }
    }

    @Transactional
    public void startAllWaiting(AdminActor actor, String ip) {
        requireAi();
        for (StudyMaterial material : materials.findByStatusOrderByIdAsc(MaterialStatus.WAITING)) {
            material.queue();
            record(actor, ip, "STUDY_MATERIAL_STARTED", material);
        }
    }

    @Transactional
    public void stop(Long id) {
        StudyMaterial material = requireMaterial(id);
        if (material.getStatus() == MaterialStatus.QUEUED) {
            material.stop();
        }
    }

    /** Approved questions stay in the bank. The rest go with the PDF. */
    @Transactional
    public void delete(Long id, AdminActor actor, String ip) {
        StudyMaterial material = requireMaterial(id);
        questions.deleteUnapproved(id);
        materials.delete(material);
        record(actor, ip, "STUDY_MATERIAL_DELETED", material);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.delete(material.getStorageKey());
            }
        });
    }

    public InputStream open(Long id) {
        return storage.open(requireMaterial(id).getStorageKey());
    }

    @Transactional(readOnly = true)
    public PageResponse<QuestionDto> questions(QuestionFilter filter, int page, int size) {
        return response(
                questions.findAll(matching(filter), pageRequest(page, size, Sort.by("id"))), QuestionDto::of);
    }

    public List<BankQuestionRepository.PlaceCount> places() {
        return questions.countByPlace();
    }

    @Transactional
    public QuestionDto edit(Long id, EditQuestionRequest request) {
        BankQuestion q = questions.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found"));
        boolean multipleChoice = request.type() == QuestionType.MULTIPLE_CHOICE;
        List<String> options = multipleChoice
                ? request.options().stream().map(QuestionSaver::clean).toList()
                : List.of();
        List<Integer> correct = multipleChoice
                ? request.correctOptions().stream().distinct().sorted().toList()
                : List.of();
        if (correct.stream().anyMatch(n -> n < 0 || n >= options.size())) {
            throw new BadRequestException("The correct option must be one of the options");
        }
        String answer = QuestionSaver.clean(request.answer());
        if (!answer.equals(q.getAnswer()) || !correct.equals(q.getCorrectOptions())) {
            q.setAnswerSource(AnswerSource.ADMIN);
        }
        q.setSubject(QuestionSaver.clean(request.subject()));
        q.setGrade(QuestionSaver.clean(request.grade()));
        q.setChapter(QuestionSaver.clean(request.chapter()));
        q.setTopic(QuestionSaver.clean(request.topic()));
        q.setSubtopic(QuestionSaver.clean(request.subtopic()));
        q.setDifficulty(request.difficulty());
        q.setType(request.type());
        q.setText(QuestionSaver.clean(request.text()));
        q.setOptions(options);
        q.setCorrectOptions(correct);
        q.setAnswer(answer);
        q.setExplanation(QuestionSaver.clean(request.explanation()));
        q.setNeedsFigure(request.needsFigure());
        q.setStatus(request.status());
        if (q.getStatus() == ReviewStatus.APPROVED && q.missingForApproval() != null) {
            throw new BadRequestException("This question can't be approved: " + q.missingForApproval());
        }
        return QuestionDto.of(q);
    }

    @Transactional
    public ReviewResult review(ReviewRequest request) {
        int changed = 0;
        int incomplete = 0;
        for (BankQuestion q : questions.findAllById(request.ids())) {
            if (request.status() == ReviewStatus.APPROVED && q.missingForApproval() != null) {
                incomplete++;
            } else {
                q.setStatus(request.status());
                changed++;
            }
        }
        return new ReviewResult(changed, incomplete);
    }

    private static Specification<BankQuestion> matching(QuestionFilter f) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            // An empty value is a real choice here: questions without a subtopic, for example.
            Map<String, String> places = new HashMap<>();
            places.put("subject", f.subject());
            places.put("grade", f.grade());
            places.put("chapter", f.chapter());
            places.put("topic", f.topic());
            places.put("subtopic", f.subtopic());
            places.forEach((field, value) -> {
                if (value != null) {
                    all.add(cb.equal(root.get(field), value));
                }
            });
            if (f.difficulty() != null) {
                all.add(cb.equal(root.get("difficulty"), f.difficulty()));
            }
            if (f.status() != null) {
                all.add(cb.equal(root.get("status"), f.status()));
            }
            if (f.materialId() != null) {
                all.add(cb.equal(root.get("material").get("id"), f.materialId()));
            }
            if (f.search() != null && !f.search().isBlank()) {
                String words = f.search().strip().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_");
                all.add(cb.like(cb.lower(root.get("text")), "%" + words + "%", '!'));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    private void requireAi() {
        if (!extractor.isReady()) {
            throw new BadRequestException("The AI is not switched on yet. Your PDFs are saved and can be sorted later");
        }
    }

    private StudyMaterial requireMaterial(Long id) {
        return materials.findById(id).orElseThrow(() -> new ResourceNotFoundException("PDF not found"));
    }

    private void record(AdminActor actor, String ip, String action, StudyMaterial material) {
        audit.record(actor.id(), actor.username(), action, "STUDY_MATERIAL", String.valueOf(material.getId()),
                null, null, material.getFileName(), ip);
    }

    private static ResponseStatusException alreadyUploaded() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "This PDF is already uploaded");
    }

    private static String copyAndHash(MultipartFile file, Path target) throws IOException {
        try (InputStream in = file.getInputStream();
                DigestInputStream hashed = new DigestInputStream(in, MessageDigest.getInstance("SHA-256"));
                var out = Files.newOutputStream(target)) {
            hashed.transferTo(out);
            return HexFormat.of().formatHex(hashed.getMessageDigest().digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            if (file != null) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            // A leftover temporary file does no harm.
        }
    }

    private static String displayName(String original) {
        String name = QuestionSaver.clean(original).replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        return name.isBlank() ? "document.pdf" : name.substring(0, Math.min(name.length(), 255));
    }

    private static String shortName(String value) {
        String name = QuestionSaver.clean(value).replaceAll("\\s+", " ");
        return name.substring(0, Math.min(name.length(), 120));
    }

    private static PageRequest pageRequest(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), MAX_PAGE_SIZE), sort);
    }

    private static <T, R> PageResponse<R> response(Page<T> page, Function<T, R> map) {
        return new PageResponse<>(page.map(map).getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
