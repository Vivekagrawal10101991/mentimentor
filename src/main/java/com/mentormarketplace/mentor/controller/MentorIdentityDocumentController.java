package com.mentormarketplace.mentor.controller;

import com.mentormarketplace.mentor.dto.MentorIdentityDocumentResponse;
import com.mentormarketplace.mentor.dto.MentorIdentityDocumentsStatusResponse;
import com.mentormarketplace.mentor.model.MentorIdentityDocumentKind;
import com.mentormarketplace.mentor.service.MentorIdentityDocumentService;
import java.util.Locale;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class MentorIdentityDocumentController {

    private final MentorIdentityDocumentService mentorIdentityDocumentService;

    public MentorIdentityDocumentController(MentorIdentityDocumentService mentorIdentityDocumentService) {
        this.mentorIdentityDocumentService = mentorIdentityDocumentService;
    }

    @GetMapping("/mentors/me/identity-documents")
    public ResponseEntity<MentorIdentityDocumentsStatusResponse> status() {
        return ResponseEntity.ok(mentorIdentityDocumentService.getStatus(currentUserId()));
    }

    @PostMapping(
            value = "/mentors/me/identity-documents/{kind}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<MentorIdentityDocumentResponse> upload(
            @PathVariable String kind,
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.ok(
                mentorIdentityDocumentService.upload(currentUserId(), parseKind(kind), file)
        );
    }

    @DeleteMapping("/mentors/me/identity-documents/{kind}")
    public ResponseEntity<MentorIdentityDocumentResponse> delete(@PathVariable String kind) {
        return ResponseEntity.ok(
                mentorIdentityDocumentService.delete(currentUserId(), parseKind(kind))
        );
    }

    @GetMapping("/mentors/me/identity-documents/{kind}/content")
    public ResponseEntity<Resource> content(@PathVariable String kind) {
        return mentorIdentityDocumentService.streamForOwner(currentUserId(), parseKind(kind));
    }

    private static MentorIdentityDocumentKind parseKind(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document kind is required");
        }
        try {
            return MentorIdentityDocumentKind.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Document kind must be pan or aadhaar"
            );
        }
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UUID id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return id;
    }
}
