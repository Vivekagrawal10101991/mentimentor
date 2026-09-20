package com.mentormarketplace.mentor.service;

import com.mentormarketplace.mentor.dto.MentorResumeResponse;
import com.mentormarketplace.mentor.dto.MentorShowcaseResponse;
import com.mentormarketplace.mentor.dto.MentorWorkListResponse;
import com.mentormarketplace.mentor.dto.MentorWorkItemResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

public interface MentorEvidenceService {

    MentorWorkListResponse listMyWork(UUID userId);

    MentorWorkItemResponse uploadWorkImage(UUID userId, MultipartFile file, String caption);

    MentorWorkListResponse reorderWork(UUID userId, List<UUID> orderedIds);

    void deleteWorkItem(UUID userId, UUID workItemId);

    ResponseEntity<Resource> streamMyWorkContent(UUID userId, UUID workItemId);

    ResponseEntity<Resource> streamPublicWorkContent(UUID mentorId, UUID workItemId);

    MentorResumeResponse getMyResume(UUID userId);

    MentorResumeResponse uploadResume(UUID userId, MultipartFile file);

    MentorResumeResponse deleteResume(UUID userId);

    ResponseEntity<Resource> streamMyResume(UUID userId);

    ResponseEntity<Resource> streamPublicResume(UUID mentorId);

    MentorShowcaseResponse getPublicShowcase(UUID mentorId);

    long countWorkItems(UUID mentorId);

    boolean hasResume(UUID mentorId);
}
