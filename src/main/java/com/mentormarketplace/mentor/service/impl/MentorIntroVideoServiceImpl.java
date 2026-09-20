package com.mentormarketplace.mentor.service.impl;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.MediaStorageProperties;
import com.mentormarketplace.media.MediaStorage;
import com.mentormarketplace.mentor.MentorTrack;
import com.mentormarketplace.mentor.dto.IntroVideoResponse;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.mentor.service.MentorIntroVideoService;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MentorIntroVideoServiceImpl implements MentorIntroVideoService {

    private static final String PLAYBACK_PATH = "/mentors/me/intro-video/content";
    private static final long MAX_ORIGINAL_FILENAME = 255;

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "video/mp4",
            "video/webm",
            "video/quicktime",
            "video/x-m4v",
            "video/m4v"
    );

    private static final Map<String, String> EXT_BY_TYPE = Map.of(
            "video/mp4", ".mp4",
            "video/webm", ".webm",
            "video/quicktime", ".mov",
            "video/x-m4v", ".m4v",
            "video/m4v", ".m4v"
    );

    private static final Map<String, String> TYPE_BY_EXT = Map.of(
            ".mp4", "video/mp4",
            ".webm", "video/webm",
            ".mov", "video/quicktime",
            ".m4v", "video/m4v",
            ".qt", "video/quicktime"
    );

    private final MentorRepository mentorRepository;
    private final UserRepository userRepository;
    private final MediaStorage mediaStorage;
    private final MediaStorageProperties mediaProperties;

    public MentorIntroVideoServiceImpl(
            MentorRepository mentorRepository,
            UserRepository userRepository,
            MediaStorage mediaStorage,
            MediaStorageProperties mediaProperties
    ) {
        this.mentorRepository = mentorRepository;
        this.userRepository = userRepository;
        this.mediaStorage = mediaStorage;
        this.mediaProperties = mediaProperties;
    }

    @Override
    @Transactional(readOnly = true)
    public IntroVideoResponse getStatus(UUID userId) {
        Mentor mentor = requireMentor(userId);
        return toResponse(mentor);
    }

    @Override
    @Transactional
    public IntroVideoResponse upload(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a video file to upload");
        }

        long maxBytes = mediaProperties.maxFileBytes();
        if (file.getSize() > maxBytes) {
            throw new BadRequestException(
                    "Video is too large. Maximum size is " + (maxBytes / (1024 * 1024)) + " MB"
            );
        }

        String resolvedType = resolveContentType(file);
        String extension = EXT_BY_TYPE.get(resolvedType);
        if (extension == null) {
            throw new BadRequestException("Unsupported video format. Use MP4, WebM, MOV, or M4V");
        }

        Mentor mentor = requireMentor(userId);
        String storageKey = "mentors/" + mentor.getId() + "/intro/" + UUID.randomUUID() + extension;

        try (InputStream in = file.getInputStream()) {
            mediaStorage.store(storageKey, in, file.getSize());
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded video");
        }

        String previousKey = mentor.getIntroVideoStorageKey();
        mentor.setIntroVideoStorageKey(storageKey);
        mentor.setIntroVideoContentType(resolvedType);
        mentor.setIntroVideoSizeBytes(file.getSize());
        mentor.setIntroVideoOriginalFilename(sanitizeOriginalFilename(file.getOriginalFilename()));
        mentor.setIntroVideoUploadedAt(Instant.now());
        Mentor saved = mentorRepository.save(mentor);

        if (previousKey != null && !previousKey.equals(storageKey)) {
            mediaStorage.delete(previousKey);
        }

        return toResponse(saved);
    }

    @Override
    @Transactional
    public IntroVideoResponse delete(UUID userId) {
        Mentor mentor = requireMentor(userId);
        String key = mentor.getIntroVideoStorageKey();
        mentor.setIntroVideoStorageKey(null);
        mentor.setIntroVideoContentType(null);
        mentor.setIntroVideoSizeBytes(null);
        mentor.setIntroVideoOriginalFilename(null);
        mentor.setIntroVideoUploadedAt(null);
        Mentor saved = mentorRepository.save(mentor);
        if (key != null) {
            mediaStorage.delete(key);
        }
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamForOwner(UUID userId) {
        Mentor mentor = requireMentor(userId);
        return streamMentorVideo(mentor);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamPublic(UUID mentorId) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        if (!MentorTrack.isShowcasePubliclyVisible(mentor)) {
            throw new ResourceNotFoundException("Introduction video is not publicly available");
        }
        return streamMentorVideo(mentor);
    }

    private ResponseEntity<Resource> streamMentorVideo(Mentor mentor) {
        String key = mentor.getIntroVideoStorageKey();
        if (key == null || key.isBlank() || !mediaStorage.exists(key)) {
            throw new ResourceNotFoundException("Introduction video not found");
        }
        InputStream stream = mediaStorage.open(key);
        String contentType = mentor.getIntroVideoContentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM_VALUE
                : mentor.getIntroVideoContentType();
        Long size = mentor.getIntroVideoSizeBytes();
        InputStreamResource resource = new InputStreamResource(stream);
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .contentType(MediaType.parseMediaType(contentType));
        if (size != null && size > 0) {
            builder.contentLength(size);
        }
        return builder.body(resource);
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
        mentor.setLanguages(new java.util.ArrayList<>(java.util.List.of("en")));
        mentor.setExpertise(new java.util.ArrayList<>());
        mentor.setModalities(new java.util.ArrayList<>(java.util.List.of("video")));
        mentor.setBio("MentiMentor profile is being built. Details will appear after onboarding.");
        mentor.setRating(java.math.BigDecimal.ZERO);
        mentor.setOnboardingStatus("IN_PROGRESS");
        mentor.setOnboardingStep(1);
        return mentorRepository.save(mentor);
    }

    private static IntroVideoResponse toResponse(Mentor mentor) {
        boolean has = mentor.getIntroVideoStorageKey() != null && !mentor.getIntroVideoStorageKey().isBlank();
        if (!has) {
            return IntroVideoResponse.empty(mentor.getId());
        }
        long size = mentor.getIntroVideoSizeBytes() == null ? 0L : mentor.getIntroVideoSizeBytes();
        return new IntroVideoResponse(
                mentor.getId(),
                true,
                mentor.getIntroVideoContentType(),
                size,
                mentor.getIntroVideoUploadedAt(),
                PLAYBACK_PATH
        );
    }

    private String resolveContentType(MultipartFile file) {
        String declared = file.getContentType() == null ? "" : file.getContentType().trim().toLowerCase(Locale.ROOT);
        // Strip parameters e.g. video/mp4; codecs=...
        int semi = declared.indexOf(';');
        if (semi > 0) {
            declared = declared.substring(0, semi).trim();
        }

        String fromName = extensionOf(file.getOriginalFilename());
        String typeFromExt = fromName == null ? null : TYPE_BY_EXT.get(fromName);

        if (ALLOWED_CONTENT_TYPES.contains(declared)) {
            // Prefer extension mapping when browser sends generic/odd type mismatch
            if (typeFromExt != null && !typeFromExt.equals(declared)) {
                // Allow if both are in allowlist family
                if (ALLOWED_CONTENT_TYPES.contains(typeFromExt)) {
                    return typeFromExt;
                }
            }
            return declared.equals("video/m4v") ? "video/x-m4v" : declared;
        }

        if (typeFromExt != null && ALLOWED_CONTENT_TYPES.contains(typeFromExt)) {
            return typeFromExt;
        }

        throw new BadRequestException("Unsupported video format. Use MP4, WebM, MOV, or M4V");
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
}
