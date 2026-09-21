package com.mentormarketplace.admin.service;

import com.mentormarketplace.admin.dto.PendingKycResponse;
import com.mentormarketplace.mentor.model.MentorIdentityDocumentKind;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

public interface AdminKycService {

    PendingKycResponse listPending();

    void approveParentSubmission(UUID parentDetailsId);

    void rejectParentSubmission(UUID parentDetailsId, String reason);

    void approveUserSelfKyc(UUID userId);

    void rejectUserSelfKyc(UUID userId, String reason);

    void approveMentorVerification(UUID mentorId);

    void rejectMentorVerification(UUID mentorId, String reason);

    ResponseEntity<Resource> streamMentorDocument(UUID mentorId, MentorIdentityDocumentKind kind);
}
