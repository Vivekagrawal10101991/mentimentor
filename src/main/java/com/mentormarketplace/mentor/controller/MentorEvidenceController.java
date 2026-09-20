package com.mentormarketplace.mentor.controller;

import com.mentormarketplace.mentor.dto.MentorResumeResponse;
import com.mentormarketplace.mentor.dto.MentorShowcaseResponse;
import com.mentormarketplace.mentor.dto.MentorWorkItemResponse;
import com.mentormarketplace.mentor.dto.MentorWorkListResponse;
import com.mentormarketplace.mentor.service.MentorEvidenceService;
import java.util.List;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class MentorEvidenceController {

    private final MentorEvidenceService mentorEvidenceService;

    public MentorEvidenceController(MentorEvidenceService mentorEvidenceService) {
        this.mentorEvidenceService = mentorEvidenceService;
    }

    @GetMapping("/mentors/me/work")
    public ResponseEntity<MentorWorkListResponse> listMyWork() {
        return ResponseEntity.ok(mentorEvidenceService.listMyWork(currentUserId()));
    }

    @PostMapping(value = "/mentors/me/work", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MentorWorkItemResponse> uploadWork(
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "caption", required = false) String caption
    ) {
        return ResponseEntity.ok(mentorEvidenceService.uploadWorkImage(currentUserId(), file, caption));
    }

    @PutMapping("/mentors/me/work/order")
    public ResponseEntity<MentorWorkListResponse> reorderWork(@RequestBody ReorderRequest body) {
        List<UUID> ids = body == null || body.orderedIds() == null ? List.of() : body.orderedIds();
        return ResponseEntity.ok(mentorEvidenceService.reorderWork(currentUserId(), ids));
    }

    @DeleteMapping("/mentors/me/work/{workItemId}")
    public ResponseEntity<Void> deleteWork(@PathVariable UUID workItemId) {
        mentorEvidenceService.deleteWorkItem(currentUserId(), workItemId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mentors/me/work/{workItemId}/content")
    public ResponseEntity<Resource> streamMyWork(@PathVariable UUID workItemId) {
        return mentorEvidenceService.streamMyWorkContent(currentUserId(), workItemId);
    }

    @GetMapping("/mentors/{mentorId}/work/{workItemId}/content")
    public ResponseEntity<Resource> streamPublicWork(
            @PathVariable UUID mentorId,
            @PathVariable UUID workItemId
    ) {
        return mentorEvidenceService.streamPublicWorkContent(mentorId, workItemId);
    }

    @GetMapping("/mentors/me/resume")
    public ResponseEntity<MentorResumeResponse> getMyResume() {
        return ResponseEntity.ok(mentorEvidenceService.getMyResume(currentUserId()));
    }

    @PostMapping(value = "/mentors/me/resume", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MentorResumeResponse> uploadResume(@RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(mentorEvidenceService.uploadResume(currentUserId(), file));
    }

    @DeleteMapping("/mentors/me/resume")
    public ResponseEntity<MentorResumeResponse> deleteResume() {
        return ResponseEntity.ok(mentorEvidenceService.deleteResume(currentUserId()));
    }

    @GetMapping("/mentors/me/resume/content")
    public ResponseEntity<Resource> streamMyResume() {
        return mentorEvidenceService.streamMyResume(currentUserId());
    }

    @GetMapping("/mentors/{mentorId}/resume/content")
    public ResponseEntity<Resource> streamPublicResume(@PathVariable UUID mentorId) {
        return mentorEvidenceService.streamPublicResume(mentorId);
    }

    @GetMapping("/mentors/{mentorId}/showcase")
    public ResponseEntity<MentorShowcaseResponse> getShowcase(@PathVariable UUID mentorId) {
        return ResponseEntity.ok(mentorEvidenceService.getPublicShowcase(mentorId));
    }

    public record ReorderRequest(List<UUID> orderedIds) {
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UUID id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return id;
    }
}
