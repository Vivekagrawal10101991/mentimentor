package com.mentormarketplace.mentor.service.impl;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.media.MediaStorage;
import com.mentormarketplace.mentor.dto.MentorIdentityDocumentResponse;
import com.mentormarketplace.mentor.dto.MentorIdentityDocumentsStatusResponse;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorIdentityDocumentKind;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.mentor.service.MentorIdentityDocumentService;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.io.IOException;
import java.io.InputStream;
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
public class MentorIdentityDocumentServiceImpl implements MentorIdentityDocumentService {

    private static final long MAX_BYTES = 10L * 1024L * 1024L;
    private static final long MAX_ORIGINAL_FILENAME = 255;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "application/pdf"
    );

    private static final Map<String, String> EXT_BY_TYPE = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "application/pdf", ".pdf"
    );

    private final MentorRepository mentorRepository;
    private final UserRepository userRepository;
    private final MediaStorage mediaStorage;

    public MentorIdentityDocumentServiceImpl(
            MentorRepository mentorRepository,
            UserRepository userRepository,
            MediaStorage mediaStorage
    ) {
        this.mentorRepository = mentorRepository;
        this.userRepository = userRepository;
        this.mediaStorage = mediaStorage;
    }

    @Override
    @Transactional(readOnly = true)
    public MentorIdentityDocumentsStatusResponse getStatus(UUID userId) {
        Mentor mentor = requireMentor(userId);
        return new MentorIdentityDocumentsStatusResponse(
                toResponse(mentor, MentorIdentityDocumentKind.PAN, true),
                toResponse(mentor, MentorIdentityDocumentKind.AADHAAR, true)
        );
    }

    @Override
    @Transactional
    public MentorIdentityDocumentResponse upload(
            UUID userId,
            MentorIdentityDocumentKind kind,
            MultipartFile file
    ) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a file to upload");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Document is too large. Maximum size is 10 MB");
        }

        String contentType = resolveContentType(file);
        String extension = EXT_BY_TYPE.get(contentType);
        Mentor mentor = requireMentor(userId);
        String folder = kind == MentorIdentityDocumentKind.PAN ? "pan" : "aadhaar";
        String storageKey = "mentors/" + mentor.getId() + "/identity/" + folder + "/"
                + UUID.randomUUID() + extension;

        try (InputStream in = file.getInputStream()) {
            mediaStorage.store(storageKey, in, file.getSize());
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded document");
        }

        String previous = clearAndSetDocument(mentor, kind, storageKey, contentType, file);
        Mentor saved = mentorRepository.save(mentor);
        if (previous != null && !previous.equals(storageKey)) {
            mediaStorage.delete(previous);
        }
        return toResponse(saved, kind, true);
    }

    @Override
    @Transactional
    public MentorIdentityDocumentResponse delete(UUID userId, MentorIdentityDocumentKind kind) {
        Mentor mentor = requireMentor(userId);
        String previous = clearAndSetDocument(mentor, kind, null, null, null);
        Mentor saved = mentorRepository.save(mentor);
        if (previous != null) {
            mediaStorage.delete(previous);
        }
        return toResponse(saved, kind, true);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamForOwner(UUID userId, MentorIdentityDocumentKind kind) {
        return stream(requireMentor(userId), kind);
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamForAdmin(UUID mentorId, MentorIdentityDocumentKind kind) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        return stream(mentor, kind);
    }

    private ResponseEntity<Resource> stream(Mentor mentor, MentorIdentityDocumentKind kind) {
        String key = storageKey(mentor, kind);
        if (key == null || key.isBlank() || !mediaStorage.exists(key)) {
            throw new ResourceNotFoundException(kind.name() + " document not found");
        }
        String contentType = contentType(mentor, kind);
        Long size = sizeBytes(mentor, kind);
        InputStreamResource resource = new InputStreamResource(mediaStorage.open(key));
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .contentType(MediaType.parseMediaType(
                        contentType == null || contentType.isBlank()
                                ? MediaType.APPLICATION_OCTET_STREAM_VALUE
                                : contentType
                ));
        if (size != null && size > 0) {
            builder.contentLength(size);
        }
        return builder.body(resource);
    }

    private String clearAndSetDocument(
            Mentor mentor,
            MentorIdentityDocumentKind kind,
            String storageKey,
            String contentType,
            MultipartFile file
    ) {
        String previous;
        if (kind == MentorIdentityDocumentKind.PAN) {
            previous = mentor.getPanDocumentStorageKey();
            mentor.setPanDocumentStorageKey(storageKey);
            mentor.setPanDocumentContentType(contentType);
            mentor.setPanDocumentOriginalFilename(
                    file == null ? null : sanitizeOriginalFilename(file.getOriginalFilename())
            );
            mentor.setPanDocumentSizeBytes(file == null ? null : file.getSize());
        } else {
            previous = mentor.getAadhaarDocumentStorageKey();
            mentor.setAadhaarDocumentStorageKey(storageKey);
            mentor.setAadhaarDocumentContentType(contentType);
            mentor.setAadhaarDocumentOriginalFilename(
                    file == null ? null : sanitizeOriginalFilename(file.getOriginalFilename())
            );
            mentor.setAadhaarDocumentSizeBytes(file == null ? null : file.getSize());
        }
        return previous;
    }

    private MentorIdentityDocumentResponse toResponse(
            Mentor mentor,
            MentorIdentityDocumentKind kind,
            boolean ownerPaths
    ) {
        boolean uploaded = storageKey(mentor, kind) != null && !storageKey(mentor, kind).isBlank();
        String path = null;
        if (uploaded) {
            String segment = kind.name().toLowerCase(Locale.ROOT);
            path = ownerPaths
                    ? "/mentors/me/identity-documents/" + segment + "/content"
                    : "/admin/kyc/mentors/" + mentor.getId() + "/documents/" + segment;
        }
        return new MentorIdentityDocumentResponse(
                kind.name(),
                uploaded,
                contentType(mentor, kind),
                originalFilename(mentor, kind),
                sizeBytes(mentor, kind),
                path
        );
    }

    private static String storageKey(Mentor mentor, MentorIdentityDocumentKind kind) {
        return kind == MentorIdentityDocumentKind.PAN
                ? mentor.getPanDocumentStorageKey()
                : mentor.getAadhaarDocumentStorageKey();
    }

    private static String contentType(Mentor mentor, MentorIdentityDocumentKind kind) {
        return kind == MentorIdentityDocumentKind.PAN
                ? mentor.getPanDocumentContentType()
                : mentor.getAadhaarDocumentContentType();
    }

    private static String originalFilename(Mentor mentor, MentorIdentityDocumentKind kind) {
        return kind == MentorIdentityDocumentKind.PAN
                ? mentor.getPanDocumentOriginalFilename()
                : mentor.getAadhaarDocumentOriginalFilename();
    }

    private static Long sizeBytes(Mentor mentor, MentorIdentityDocumentKind kind) {
        return kind == MentorIdentityDocumentKind.PAN
                ? mentor.getPanDocumentSizeBytes()
                : mentor.getAadhaarDocumentSizeBytes();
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
        mentor.setVerificationStatus("PENDING");
        return mentorRepository.save(mentor);
    }

    private String resolveContentType(MultipartFile file) {
        String declared = normalizeMime(file.getContentType());
        if (ALLOWED_TYPES.contains(declared)) {
            return declared;
        }
        String fromName = extensionOf(file.getOriginalFilename());
        if (fromName != null) {
            return switch (fromName) {
                case ".jpg", ".jpeg" -> "image/jpeg";
                case ".png" -> "image/png";
                case ".webp" -> "image/webp";
                case ".pdf" -> "application/pdf";
                default -> throw new BadRequestException(
                        "Unsupported document format. Use JPG, PNG, WebP, or PDF"
                );
            };
        }
        throw new BadRequestException("Unsupported document format. Use JPG, PNG, WebP, or PDF");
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
}
