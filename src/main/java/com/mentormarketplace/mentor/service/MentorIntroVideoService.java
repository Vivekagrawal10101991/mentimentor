package com.mentormarketplace.mentor.service;

import com.mentormarketplace.mentor.dto.IntroVideoResponse;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

public interface MentorIntroVideoService {

    IntroVideoResponse getStatus(UUID userId);

    IntroVideoResponse upload(UUID userId, MultipartFile file);

    IntroVideoResponse delete(UUID userId);

    ResponseEntity<Resource> streamForOwner(UUID userId);

    ResponseEntity<Resource> streamPublic(UUID mentorId);
}
