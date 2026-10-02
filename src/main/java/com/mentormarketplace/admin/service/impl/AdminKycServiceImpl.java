package com.mentormarketplace.admin.service.impl;

import com.mentormarketplace.admin.dto.MentorKycQueueItem;
import com.mentormarketplace.admin.dto.ParentKycQueueItem;
import com.mentormarketplace.admin.dto.PendingKycResponse;
import com.mentormarketplace.admin.dto.UserSelfKycQueueItem;
import com.mentormarketplace.admin.ops.support.AdminActorResolver;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.admin.service.AdminKycService;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.common.model.KycStatus;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorIdentityDocumentKind;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.mentor.service.MentorIdentityDocumentService;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.NotificationRelatedEntityType;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.service.NotificationPort;
import com.mentormarketplace.parent.model.ParentDetails;
import com.mentormarketplace.parent.repository.ParentDetailsRepository;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AdminKycServiceImpl implements AdminKycService {

    private final ParentDetailsRepository parentDetailsRepository;
    private final UserRepository userRepository;
    private final MentorRepository mentorRepository;
    private final MentorIdentityDocumentService mentorIdentityDocumentService;
    private final AdminAuditService adminAuditService;
    private final AdminActorResolver adminActorResolver;
    private final NotificationPort notificationService;

    public AdminKycServiceImpl(
            ParentDetailsRepository parentDetailsRepository,
            UserRepository userRepository,
            MentorRepository mentorRepository,
            MentorIdentityDocumentService mentorIdentityDocumentService,
            AdminAuditService adminAuditService,
            AdminActorResolver adminActorResolver,
            NotificationPort notificationService
    ) {
        this.parentDetailsRepository = parentDetailsRepository;
        this.userRepository = userRepository;
        this.mentorRepository = mentorRepository;
        this.mentorIdentityDocumentService = mentorIdentityDocumentService;
        this.adminAuditService = adminAuditService;
        this.adminActorResolver = adminActorResolver;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(readOnly = true)
    public PendingKycResponse listPending() {
        List<ParentKycQueueItem> parents = parentDetailsRepository
                .findByKycStatusOrderByCreatedAtAsc(KycStatus.SUBMITTED)
                .stream()
                .map(this::toParentItem)
                .toList();
        List<UserSelfKycQueueItem> adults = userRepository
                .findBySelfKycStatusOrderByCreatedAtAsc(KycStatus.SUBMITTED)
                .stream()
                .map(this::toSelfItem)
                .toList();
        List<MentorKycQueueItem> mentors = mentorRepository
                .findByVerificationStatusIgnoreCase("UNDER_REVIEW")
                .stream()
                .sorted(java.util.Comparator.comparing(
                        Mentor::getUpdatedAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())
                ))
                .map(this::toMentorItem)
                .toList();
        return new PendingKycResponse(parents, adults, mentors);
    }

    @Override
    @Transactional
    public void approveParentSubmission(UUID parentDetailsId) {
        ParentDetails d = parentDetailsRepository.findById(parentDetailsId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent submission not found"));
        requireSubmitted(d.getKycStatus());
        d.setKycStatus(KycStatus.VERIFIED);
        parentDetailsRepository.save(d);
        audit("PARENT_KYC_APPROVED", "PARENT", parentDetailsId.toString(),
                KycStatus.SUBMITTED.name(), KycStatus.VERIFIED.name(), null);
    }

    @Override
    @Transactional
    public void rejectParentSubmission(UUID parentDetailsId, String reason) {
        ParentDetails d = parentDetailsRepository.findById(parentDetailsId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent submission not found"));
        requireSubmitted(d.getKycStatus());
        d.setKycStatus(KycStatus.REJECTED);
        parentDetailsRepository.save(d);
        audit("PARENT_KYC_REJECTED", "PARENT", parentDetailsId.toString(),
                KycStatus.SUBMITTED.name(), KycStatus.REJECTED.name(), reason);
    }

    @Override
    @Transactional
    public void approveUserSelfKyc(UUID userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (u.getSelfKycStatus() != KycStatus.SUBMITTED) {
            throw new BadRequestException("User self KYC is not awaiting review");
        }
        u.setSelfKycStatus(KycStatus.VERIFIED);
        userRepository.save(u);
        audit("USER_SELF_KYC_APPROVED", "MENTEE", userId.toString(),
                KycStatus.SUBMITTED.name(), KycStatus.VERIFIED.name(), null);
    }

    @Override
    @Transactional
    public void rejectUserSelfKyc(UUID userId, String reason) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (u.getSelfKycStatus() != KycStatus.SUBMITTED) {
            throw new BadRequestException("User self KYC is not awaiting review");
        }
        u.setSelfKycStatus(KycStatus.REJECTED);
        userRepository.save(u);
        audit("USER_SELF_KYC_REJECTED", "MENTEE", userId.toString(),
                KycStatus.SUBMITTED.name(), KycStatus.REJECTED.name(), reason);
    }

    @Override
    @Transactional
    public void approveMentorVerification(UUID mentorId) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        requireMentorUnderReview(mentor);
        AdminActor actor = safeActor();
        mentor.setVerificationStatus("VERIFIED");
        mentor.setVerificationRejectReason(null);
        mentor.setVerificationNeedsMoreInfo(false);
        mentor.setVerificationInfoRequestNote(null);
        mentor.setVerificationReviewedAt(Instant.now());
        if (actor != null) {
            mentor.setVerificationReviewedByAdminId(actor.id());
        }
        mentorRepository.save(mentor);
        audit("MENTOR_APPROVED", "MENTOR", mentorId.toString(),
                "UNDER_REVIEW", "VERIFIED", null);
        notifyMentor(mentor, NotificationEventType.MENTOR_APPROVED, null, null);
    }

    @Override
    @Transactional
    public void rejectMentorVerification(UUID mentorId, String reason) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        requireMentorUnderReview(mentor);
        AdminActor actor = safeActor();
        mentor.setVerificationStatus("REJECTED");
        mentor.setVerificationRejectReason(reason != null ? reason.trim() : null);
        mentor.setVerificationNeedsMoreInfo(false);
        mentor.setVerificationReviewedAt(Instant.now());
        if (actor != null) {
            mentor.setVerificationReviewedByAdminId(actor.id());
        }
        mentorRepository.save(mentor);
        audit("MENTOR_REJECTED", "MENTOR", mentorId.toString(),
                "UNDER_REVIEW", "REJECTED", reason);
        notifyMentor(mentor, NotificationEventType.MENTOR_REJECTED, reason, null);
    }

    private void notifyMentor(
            Mentor mentor,
            NotificationEventType event,
            String rejectionReason,
            String infoNote
    ) {
        try {
            if (mentor.getUser() == null) {
                return;
            }
            var builder = NotificationDispatchRequest.builder(event)
                    .recipients(mentor.getUser().getId())
                    .related(NotificationRelatedEntityType.MENTOR, mentor.getId())
                    .actionPath("/dashboard?mode=teach");
            if (rejectionReason != null && !rejectionReason.isBlank()) {
                builder.var("rejectionReason", rejectionReason.trim());
            } else {
                builder.var("rejectionReason", "Please review your profile details and try again.");
            }
            if (infoNote != null && !infoNote.isBlank()) {
                builder.var("infoRequestNote", infoNote.trim());
            }
            notificationService.notify(builder.build());
        } catch (Exception ignored) {
            // never block KYC
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> streamMentorDocument(UUID mentorId, MentorIdentityDocumentKind kind) {
        return mentorIdentityDocumentService.streamForAdmin(mentorId, kind);
    }

    private void audit(
            String action,
            String targetType,
            String targetId,
            String oldValue,
            String newValue,
            String reason
    ) {
        AdminActor actor = safeActor();
        if (actor == null) {
            return;
        }
        adminAuditService.record(
                actor.id(),
                actor.username(),
                action,
                targetType,
                targetId,
                oldValue,
                newValue,
                reason,
                clientIp()
        );
    }

    private AdminActor safeActor() {
        try {
            return adminActorResolver.requireActor();
        } catch (Exception e) {
            return null;
        }
    }

    private static String clientIp() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (!(attrs instanceof ServletRequestAttributes servletAttrs)) {
            return null;
        }
        var request = servletAttrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static void requireSubmitted(KycStatus status) {
        if (status != KycStatus.SUBMITTED) {
            throw new BadRequestException("Submission is not awaiting review");
        }
    }

    private static void requireMentorUnderReview(Mentor mentor) {
        if (!"UNDER_REVIEW".equalsIgnoreCase(mentor.getVerificationStatus())) {
            throw new BadRequestException("Mentor verification is not awaiting review");
        }
    }

    private ParentKycQueueItem toParentItem(ParentDetails d) {
        User u = d.getUser();
        return new ParentKycQueueItem(
                d.getId(),
                u.getId(),
                u.getCountryCode(),
                u.getPhoneNumber(),
                u.getAge(),
                d.getParentName(),
                d.getParentPhone(),
                maskAadhar(d.getParentAadharNumber()),
                d.getKycStatus().name()
        );
    }

    private UserSelfKycQueueItem toSelfItem(User u) {
        return new UserSelfKycQueueItem(
                u.getId(),
                u.getCountryCode(),
                u.getPhoneNumber(),
                u.getAge(),
                u.getFirstName(),
                u.getLastName(),
                maskAadhar(u.getSelfAadharReference()),
                u.getSelfKycStatus().name()
        );
    }

    private MentorKycQueueItem toMentorItem(Mentor mentor) {
        User u = mentor.getUser();
        boolean hasPan = mentor.getPanDocumentStorageKey() != null
                && !mentor.getPanDocumentStorageKey().isBlank();
        boolean hasAadhaar = mentor.getAadhaarDocumentStorageKey() != null
                && !mentor.getAadhaarDocumentStorageKey().isBlank();
        String phonePrefix = u == null ? null : u.getCountryCode();
        boolean hasRealPhone = phonePrefix != null
                && !phonePrefix.isBlank()
                && !"+999".equals(phonePrefix.trim());
        return new MentorKycQueueItem(
                mentor.getId(),
                u == null ? null : u.getId(),
                u == null ? null : u.getFirstName(),
                u == null ? null : u.getLastName(),
                u == null ? null : u.getEmail(),
                hasRealPhone ? phonePrefix : null,
                hasRealPhone && u != null ? u.getPhoneNumber() : null,
                hasRealPhone,
                blankToNull(mentor.getPanNumber()),
                blankToNull(mentor.getAadhaarNumber()),
                mentor.getPanLast4(),
                mentor.getAadhaarLast4(),
                hasPan,
                hasAadhaar,
                mentor.getPanDocumentContentType(),
                mentor.getAadhaarDocumentContentType(),
                hasPan ? "/admin/kyc/mentors/" + mentor.getId() + "/documents/pan" : null,
                hasAadhaar ? "/admin/kyc/mentors/" + mentor.getId() + "/documents/aadhaar" : null,
                mentor.getVerificationStatus(),
                mentor.getOnboardingStatus()
        );
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String maskAadhar(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.length() < 4) {
            return "****";
        }
        return "XXXX XXXX " + digits.substring(digits.length() - 4);
    }
}
