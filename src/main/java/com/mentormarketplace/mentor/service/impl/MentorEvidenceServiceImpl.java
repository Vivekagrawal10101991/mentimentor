package com.mentormarketplace.mentor.service.impl;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.MediaStorageProperties;
import com.mentormarketplace.media.MediaStorage;
import com.mentormarketplace.learningpackage.dto.PublicLearningPackageData;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
import com.mentormarketplace.mentor.MentorTrack;
import com.mentormarketplace.mentor.dto.MentorResumeResponse;
import com.mentormarketplace.mentor.dto.MentorShowcaseResponse;
import com.mentormarketplace.mentor.dto.MentorWorkItemResponse;
import com.mentormarketplace.mentor.dto.MentorWorkListResponse;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import com.mentormarketplace.mentor.model.MentorMediaKind;
import com.mentormarketplace.mentor.model.MentorWorkItem;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.mentor.repository.MentorWorkItemRepository;
import com.mentormarketplace.mentor.service.MentorEvidenceService;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MentorEvidenceServiceImpl implements MentorEvidenceService {

    private static final int MAX_WORK_ITEMS = 12;
    private static final long MAX_ORIGINAL_FILENAME = 255;
    private static final long MAX_IMAGE_BYTES = 15L * 1024L * 1024L;
    private static final long MAX_RESUME_BYTES = 10L * 1024L * 1024L;

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    private static final Map<String, String> IMAGE_EXT = Map.of(
            "image/jpeg", ".jpg",
            "image/jpg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif"
    );

    private static final Set<String> ALLOWED_RESUME_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private static final Map<String, String> RESUME_EXT = Map.of(
            "application/pdf", ".pdf",
            "application/msword", ".doc",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", ".docx"
    );

    private final MentorRepository mentorRepository;
    private final MentorWorkItemRepository workItemRepository;
    private final UserRepository userRepository;
    private final MediaStorage mediaStorage;
    private final MediaStorageProperties mediaProperties;
    private final LearningPackageService learningPackageService;

    public MentorEvidenceServiceImpl(
            MentorRepository mentorRepository,
            MentorWorkItemRepository workItemRepository,
            UserRepository userRepository,
            MediaStorage mediaStorage,
            MediaStorageProperties mediaProperties,
            @Lazy LearningPackageService learningPackageService
    ) {
        this.mentorRepository = mentorRepository;
        this.workItemRepository = workItemRepository;
        this.userRepository = userRepository;
        this.mediaStorage = mediaStorage;
        this.mediaProperties = mediaProperties;
        this.learningPackageService = learningPackageService;
    }

    @Override
    @Transactional(readOnly = true)
    public MentorWorkListResponse listMyWork(UUID userId) {
        Mentor mentor = requireMentor(userId);
        return new MentorWorkListResponse(mentor.getId(), mapWorkItems(mentor.getId(), true));
    }

    @Override
    @Transactional
    public MentorWorkItemResponse uploadWorkImage(UUID userId, MultipartFile file, String caption) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select an image to upload");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new BadRequestException("Image is too large. Maximum size is 15 MB");
        }
        if (file.getSize() > mediaProperties.maxFileBytes()) {
            throw new BadRequestException("Image exceeds the configured upload limit");
        }

        String contentType = resolveImageType(file);
        String extension = IMAGE_EXT.get(contentType);
        Mentor mentor = requireMentor(userId);

        long existing = workItemRepository.countByMentorId(mentor.getId());
        if (existing >= MAX_WORK_ITEMS) {
            throw new BadRequestException("You can upload up to " + MAX_WORK_ITEMS + " work images");
        }

        String storageKey = "mentors/" + mentor.getId() + "/work/" + UUID.randomUUID() + extension;
        try (InputStream in = file.getInputStream()) {
            mediaStorage.store(storageKey, in, file.getSize());
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded image");
        }

        MentorWorkItem item = new MentorWorkItem();
        item.setMentor(mentor);
        item.setMediaKind(MentorMediaKind.IMAGE);
        item.setStorageKey(storageKey);
        item.setContentType(contentType.equals("image/jpg") ? "image/jpeg" : contentType);
        item.setOriginalFilename(sanitizeOriginalFilename(file.getOriginalFilename()));
        item.setSizeBytes(file.getSize());
        item.setCaption(sanitizeCaption(caption));
        item.setDisplayOrder((int) existing);

        MentorWorkItem saved = workItemRepository.save(item);
        return toWorkResponse(saved, true);
    }

    @Override
    @Transactional
    public MentorWorkListResponse reorderWork(UUID userId, List<UUID> orderedIds) {
        Mentor mentor = requireMentor(userId);
        List<MentorWorkItem> items = workItemRepository.findByMentorIdOrderByDisplayOrderAscCreatedAtAsc(mentor.getId());
        if (orderedIds == null || orderedIds.isEmpty()) {
            return new MentorWorkListResponse(mentor.getId(), mapWorkItems(mentor.getId(), true));
        }
        if (orderedIds.size() != items.size()) {
            throw new BadRequestException("Reorder list must include every work item exactly once");
        }
        Map<UUID, MentorWorkItem> byId = new HashMap<>();
        for (MentorWorkItem item : items) {
            byId.put(item.getId(), item);
        }
        Set<UUID> seen = new HashSet<>();
        int order = 0;
        for (UUID id : orderedIds) {
            if (!seen.add(id)) {
                throw new BadRequestException("Duplicate work item in reorder list");
            }
            MentorWorkItem item = byId.get(id);
            if (item == null) {
                throw new BadRequestException("Unknown work item in reorder list");
            }
            item.setDisplayOrder(order++);
        }
        workItemRepository.saveAll(items);
        return new MentorWorkListResponse(mentor.getId(), mapWorkItems(mentor.getId(), true));
    }

    @Override
    @Transactional
    public void deleteWorkItem(UUID userId, UUID workItemId) {
        Mentor mentor = requireMentor(userId);
        MentorWorkItem item = workItemRepository.findByIdAndMentorId(workItemId, mentor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Work item not found"));
        String key = item.getStorageKey();
        workItemRepository.delete(item);
        mediaStorage.delete(key);

        List<MentorWorkItem> remaining =
                workItemRepository.findByMentorIdOrderByDisplayOrderAscCreatedAtAsc(mentor.getId());
        int order = 0;
        for (MentorWorkItem remainingItem : remaining) {
            remainingItem.setDisplayOrder(order++);
        }
        workItemRepository.saveAll(remaining);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamMyWorkContent(UUID userId, UUID workItemId) {
        Mentor mentor = requireMentor(userId);
        MentorWorkItem item = workItemRepository.findByIdAndMentorId(workItemId, mentor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Work item not found"));
        return streamMedia(item.getStorageKey(), item.getContentType(), item.getSizeBytes(), false);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamPublicWorkContent(UUID mentorId, UUID workItemId) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        requirePublicShowcase(mentor);
        MentorWorkItem item = workItemRepository.findByIdAndMentorId(workItemId, mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Work item not found"));
        return streamMedia(item.getStorageKey(), item.getContentType(), item.getSizeBytes(), true);
    }

    @Override
    @Transactional(readOnly = true)
    public MentorResumeResponse getMyResume(UUID userId) {
        return toResumeResponse(requireMentor(userId), true);
    }

    @Override
    @Transactional
    public MentorResumeResponse uploadResume(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a resume file to upload");
        }
        if (file.getSize() > MAX_RESUME_BYTES) {
            throw new BadRequestException("Resume is too large. Maximum size is 10 MB");
        }

        String contentType = resolveResumeType(file);
        String extension = RESUME_EXT.get(contentType);
        Mentor mentor = requireMentor(userId);
        String storageKey = "mentors/" + mentor.getId() + "/resume/" + UUID.randomUUID() + extension;

        try (InputStream in = file.getInputStream()) {
            mediaStorage.store(storageKey, in, file.getSize());
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded resume");
        }

        String previous = mentor.getResumeStorageKey();
        mentor.setResumeStorageKey(storageKey);
        mentor.setResumeContentType(contentType);
        mentor.setResumeOriginalFilename(sanitizeOriginalFilename(file.getOriginalFilename()));
        mentor.setResumeSizeBytes(file.getSize());
        mentor.setResumeUploadedAt(Instant.now());
        Mentor saved = mentorRepository.save(mentor);

        if (previous != null && !previous.equals(storageKey)) {
            mediaStorage.delete(previous);
        }
        return toResumeResponse(saved, true);
    }

    @Override
    @Transactional
    public MentorResumeResponse deleteResume(UUID userId) {
        Mentor mentor = requireMentor(userId);
        String key = mentor.getResumeStorageKey();
        mentor.setResumeStorageKey(null);
        mentor.setResumeContentType(null);
        mentor.setResumeOriginalFilename(null);
        mentor.setResumeSizeBytes(null);
        mentor.setResumeUploadedAt(null);
        Mentor saved = mentorRepository.save(mentor);
        if (key != null) {
            mediaStorage.delete(key);
        }
        return toResumeResponse(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamMyResume(UUID userId) {
        Mentor mentor = requireMentor(userId);
        return streamResume(mentor, false);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamPublicResume(UUID mentorId) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        requirePublicShowcase(mentor);
        return streamResume(mentor, true);
    }

    @Override
    @Transactional(readOnly = true)
    public MentorShowcaseResponse getPublicShowcase(UUID mentorId) {
        Mentor mentor = mentorRepository.findByIdWithExpertise(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        if (!MentorTrack.isNonAcademicOnly(mentor)) {
            throw new ResourceNotFoundException("Showcase is only available for skill-based mentors");
        }
        requirePublicShowcase(mentor);

        User user = mentor.getUser();
        String fullName = "Mentor";
        if (user != null) {
            String first = user.getFirstName() == null ? "" : user.getFirstName().trim();
            String last = user.getLastName() == null ? "" : user.getLastName().trim();
            String joined = (first + " " + last).trim();
            if (!joined.isEmpty()) {
                fullName = joined;
            }
        }

        List<String> cats = mentor.getExpertise() == null
                ? List.of()
                : mentor.getExpertise().stream().map(MentorExpertise::getCategory).toList();
        List<String> subs = mentor.getExpertise() == null
                ? List.of()
                : mentor.getExpertise().stream().map(MentorExpertise::getSubcategory).toList();

        boolean hasIntro = mentor.getIntroVideoStorageKey() != null && !mentor.getIntroVideoStorageKey().isBlank();
        boolean hasResume = mentor.getResumeStorageKey() != null && !mentor.getResumeStorageKey().isBlank();

        return new MentorShowcaseResponse(
                mentor.getId(),
                fullName,
                mentor.getHeadline(),
                mentor.getBio(),
                mentor.getExperienceDetails(),
                cats,
                subs,
                hasIntro,
                hasIntro ? "/mentors/" + mentor.getId() + "/intro-video" : null,
                mapWorkItems(mentor.getId(), false),
                hasResume,
                hasResume ? mentor.getResumeOriginalFilename() : null,
                hasResume ? "/mentors/" + mentor.getId() + "/resume/content" : null,
                mentor.getTeachingMode(),
                mentor.getCity(),
                mentor.getVerificationStatus(),
                safePublicLearningPackages(mentor.getId())
        );
    }

    private List<PublicLearningPackageData> safePublicLearningPackages(UUID mentorId) {
        try {
            return learningPackageService.getPublicOfferings(mentorId).data();
        } catch (Exception ex) {
            return List.of();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countWorkItems(UUID mentorId) {
        return workItemRepository.countByMentorId(mentorId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasResume(UUID mentorId) {
        return mentorRepository.findById(mentorId)
                .map(m -> m.getResumeStorageKey() != null && !m.getResumeStorageKey().isBlank())
                .orElse(false);
    }

    private ResponseEntity<Resource> streamResume(Mentor mentor, boolean publicCache) {
        String key = mentor.getResumeStorageKey();
        if (key == null || key.isBlank() || !mediaStorage.exists(key)) {
            throw new ResourceNotFoundException("Resume not found");
        }
        String filename = mentor.getResumeOriginalFilename() == null ? "resume.pdf" : mentor.getResumeOriginalFilename();
        ResponseEntity.BodyBuilder builder = streamMediaBuilder(
                key,
                mentor.getResumeContentType(),
                mentor.getResumeSizeBytes(),
                publicCache
        );
        builder.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename.replace("\"", "") + "\"");
        return builder.body(new InputStreamResource(mediaStorage.open(key)));
    }

    private ResponseEntity<Resource> streamMedia(String key, String contentType, Long size, boolean publicCache) {
        return streamMediaBuilder(key, contentType, size, publicCache)
                .body(new InputStreamResource(mediaStorage.open(key)));
    }

    private ResponseEntity.BodyBuilder streamMediaBuilder(
            String key,
            String contentType,
            Long size,
            boolean publicCache
    ) {
        if (key == null || key.isBlank() || !mediaStorage.exists(key)) {
            throw new ResourceNotFoundException("Media file not found");
        }
        String type = contentType == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : contentType;
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, publicCache ? "public, max-age=3600" : "private, max-age=3600")
                .contentType(MediaType.parseMediaType(type));
        if (size != null && size > 0) {
            builder.contentLength(size);
        }
        return builder;
    }

    private List<MentorWorkItemResponse> mapWorkItems(UUID mentorId, boolean owner) {
        return workItemRepository.findByMentorIdOrderByDisplayOrderAscCreatedAtAsc(mentorId).stream()
                .map(item -> toWorkResponse(item, owner))
                .toList();
    }

    private MentorWorkItemResponse toWorkResponse(MentorWorkItem item, boolean owner) {
        String path = owner
                ? "/mentors/me/work/" + item.getId() + "/content"
                : "/mentors/" + item.getMentor().getId() + "/work/" + item.getId() + "/content";
        long size = item.getSizeBytes() == null ? 0L : item.getSizeBytes();
        return new MentorWorkItemResponse(
                item.getId(),
                item.getMediaKind() == null ? MentorMediaKind.IMAGE.name() : item.getMediaKind().name(),
                item.getContentType(),
                item.getOriginalFilename(),
                size,
                item.getCaption(),
                item.getDisplayOrder(),
                item.getCreatedAt(),
                path
        );
    }

    private MentorResumeResponse toResumeResponse(Mentor mentor, boolean owner) {
        boolean has = mentor.getResumeStorageKey() != null && !mentor.getResumeStorageKey().isBlank();
        if (!has) {
            return MentorResumeResponse.empty(mentor.getId());
        }
        long size = mentor.getResumeSizeBytes() == null ? 0L : mentor.getResumeSizeBytes();
        String path = owner
                ? "/mentors/me/resume/content"
                : "/mentors/" + mentor.getId() + "/resume/content";
        return new MentorResumeResponse(
                mentor.getId(),
                true,
                mentor.getResumeContentType(),
                size,
                mentor.getResumeOriginalFilename(),
                mentor.getResumeUploadedAt(),
                path
        );
    }

    private static void requirePublicShowcase(Mentor mentor) {
        if (!MentorTrack.isShowcasePubliclyVisible(mentor)) {
            throw new ResourceNotFoundException("Mentor showcase is not publicly available");
        }
    }

    private Mentor requireMentor(UUID userId) {
        return mentorRepository
                .findByUserId(userId)
                .orElseGet(() -> createMinimalMentor(userId));
    }

    private Mentor createMinimalMentor(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("User not found"));
        Mentor mentor = new Mentor();
        mentor.setUser(user);
        mentor.setHourlyRate(java.math.BigDecimal.valueOf(500));
        mentor.setLanguages(new ArrayList<>(List.of("en")));
        mentor.setExpertise(new ArrayList<>());
        mentor.setModalities(new ArrayList<>(List.of("video")));
        mentor.setBio("MentiMentor profile is being built. Details will appear after onboarding.");
        mentor.setRating(java.math.BigDecimal.ZERO);
        mentor.setOnboardingStatus("IN_PROGRESS");
        mentor.setOnboardingStep(1);
        return mentorRepository.save(mentor);
    }

    private String resolveImageType(MultipartFile file) {
        String declared = normalizeMime(file.getContentType());
        String fromName = extensionOf(file.getOriginalFilename());
        if (ALLOWED_IMAGE_TYPES.contains(declared)) {
            return declared.equals("image/jpg") ? "image/jpeg" : declared;
        }
        if (fromName != null) {
            return switch (fromName) {
                case ".jpg", ".jpeg" -> "image/jpeg";
                case ".png" -> "image/png";
                case ".webp" -> "image/webp";
                case ".gif" -> "image/gif";
                default -> throw new BadRequestException("Unsupported image format. Use JPG, PNG, WebP, or GIF");
            };
        }
        throw new BadRequestException("Unsupported image format. Use JPG, PNG, WebP, or GIF");
    }

    private String resolveResumeType(MultipartFile file) {
        String declared = normalizeMime(file.getContentType());
        String fromName = extensionOf(file.getOriginalFilename());
        if (ALLOWED_RESUME_TYPES.contains(declared)) {
            return declared;
        }
        if (fromName != null) {
            return switch (fromName) {
                case ".pdf" -> "application/pdf";
                case ".doc" -> "application/msword";
                case ".docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
                default -> throw new BadRequestException("Unsupported resume format. Use PDF, DOC, or DOCX");
            };
        }
        throw new BadRequestException("Unsupported resume format. Use PDF, DOC, or DOCX");
    }

    private static String normalizeMime(String raw) {
        if (raw == null) {
            return "";
        }
        String declared = raw.trim().toLowerCase(Locale.ROOT);
        int semi = declared.indexOf(';');
        if (semi > 0) {
            declared = declared.substring(0, semi).trim();
        }
        return declared;
    }

    private static String extensionOf(String filename) {
        if (filename == null || filename.isBlank()) {
            return null;
        }
        String name = filename.trim().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return null;
        }
        return name.substring(dot);
    }

    private static String sanitizeOriginalFilename(String original) {
        if (original == null || original.isBlank()) {
            return null;
        }
        String base = original.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        base = base.replaceAll("[\\r\\n\\t]", "").trim();
        if (base.length() > MAX_ORIGINAL_FILENAME) {
            base = base.substring(0, (int) MAX_ORIGINAL_FILENAME);
        }
        return base.isBlank() ? null : base;
    }

    private static String sanitizeCaption(String caption) {
        if (caption == null || caption.isBlank()) {
            return null;
        }
        String cleaned = caption.trim();
        if (cleaned.length() > 500) {
            cleaned = cleaned.substring(0, 500);
        }
        return cleaned;
    }
}
