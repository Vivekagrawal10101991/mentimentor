package com.mentormarketplace.mentor.controller;

import com.mentormarketplace.mentor.dto.IntroVideoResponse;
import com.mentormarketplace.mentor.service.MentorIntroVideoService;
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
public class MentorIntroVideoController {

    private final MentorIntroVideoService mentorIntroVideoService;

    public MentorIntroVideoController(MentorIntroVideoService mentorIntroVideoService) {
        this.mentorIntroVideoService = mentorIntroVideoService;
    }

    @GetMapping("/mentors/me/intro-video")
    public ResponseEntity<IntroVideoResponse> getMyIntroVideo() {
        return ResponseEntity.ok(mentorIntroVideoService.getStatus(currentUserId()));
    }

    @PostMapping(value = "/mentors/me/intro-video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IntroVideoResponse> uploadMyIntroVideo(
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.ok(mentorIntroVideoService.upload(currentUserId(), file));
    }

    @DeleteMapping("/mentors/me/intro-video")
    public ResponseEntity<IntroVideoResponse> deleteMyIntroVideo() {
        return ResponseEntity.ok(mentorIntroVideoService.delete(currentUserId()));
    }

    @GetMapping("/mentors/me/intro-video/content")
    public ResponseEntity<Resource> streamMyIntroVideo() {
        return mentorIntroVideoService.streamForOwner(currentUserId());
    }

    /** Public playback for learners viewing a mentor profile. */
    @GetMapping("/mentors/{mentorId}/intro-video")
    public ResponseEntity<Resource> streamPublicIntroVideo(@PathVariable UUID mentorId) {
        return mentorIntroVideoService.streamPublic(mentorId);
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UUID id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return id;
    }
}
