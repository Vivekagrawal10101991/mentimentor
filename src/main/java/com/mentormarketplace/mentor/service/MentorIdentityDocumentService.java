package com.mentormarketplace.mentor.service;

import com.mentormarketplace.mentor.dto.MentorIdentityDocumentResponse;
import com.mentormarketplace.mentor.dto.MentorIdentityDocumentsStatusResponse;
import com.mentormarketplace.mentor.model.MentorIdentityDocumentKind;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

public interface MentorIdentityDocumentService {

    MentorIdentityDocumentsStatusResponse getStatus(UUID userId);

    MentorIdentityDocumentResponse upload(UUID userId, MentorIdentityDocumentKind kind, MultipartFile file);

    MentorIdentityDocumentResponse delete(UUID userId, MentorIdentityDocumentKind kind);

    ResponseEntity<Resource> streamForOwner(UUID userId, MentorIdentityDocumentKind kind);

    ResponseEntity<Resource> streamForAdmin(UUID mentorId, MentorIdentityDocumentKind kind);
}
