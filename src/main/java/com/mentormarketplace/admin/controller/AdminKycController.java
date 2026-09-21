package com.mentormarketplace.admin.controller;

import com.mentormarketplace.admin.dto.KycRejectRequest;
import com.mentormarketplace.admin.dto.PendingKycResponse;
import com.mentormarketplace.admin.service.AdminKycService;
import com.mentormarketplace.mentor.model.MentorIdentityDocumentKind;
import jakarta.validation.Valid;
import java.util.Locale;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/admin/kyc")
public class AdminKycController {

    private final AdminKycService adminKycService;

    public AdminKycController(AdminKycService adminKycService) {
        this.adminKycService = adminKycService;
    }

    @GetMapping("/pending")
    public ResponseEntity<PendingKycResponse> pending() {
        return ResponseEntity.ok(adminKycService.listPending());
    }

    @PostMapping("/parent/{parentDetailsId}/approve")
    public ResponseEntity<Void> approveParent(@PathVariable UUID parentDetailsId) {
        adminKycService.approveParentSubmission(parentDetailsId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/parent/{parentDetailsId}/reject")
    public ResponseEntity<Void> rejectParent(
            @PathVariable UUID parentDetailsId,
            @Valid @RequestBody(required = false) KycRejectRequest body
    ) {
        adminKycService.rejectParentSubmission(
                parentDetailsId,
                body != null && body.reason() != null ? body.reason() : ""
        );
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/user-self/{userId}/approve")
    public ResponseEntity<Void> approveSelf(@PathVariable UUID userId) {
        adminKycService.approveUserSelfKyc(userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/user-self/{userId}/reject")
    public ResponseEntity<Void> rejectSelf(
            @PathVariable UUID userId,
            @Valid @RequestBody(required = false) KycRejectRequest body
    ) {
        adminKycService.rejectUserSelfKyc(
                userId,
                body != null && body.reason() != null ? body.reason() : ""
        );
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mentors/{mentorId}/approve")
    public ResponseEntity<Void> approveMentor(@PathVariable UUID mentorId) {
        adminKycService.approveMentorVerification(mentorId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mentors/{mentorId}/reject")
    public ResponseEntity<Void> rejectMentor(
            @PathVariable UUID mentorId,
            @Valid @RequestBody(required = false) KycRejectRequest body
    ) {
        adminKycService.rejectMentorVerification(
                mentorId,
                body != null && body.reason() != null ? body.reason() : ""
        );
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mentors/{mentorId}/documents/{kind}")
    public ResponseEntity<Resource> mentorDocument(
            @PathVariable UUID mentorId,
            @PathVariable String kind
    ) {
        return adminKycService.streamMentorDocument(mentorId, parseKind(kind));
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
}
