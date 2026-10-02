package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.TERMINAL_PAID;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.categories;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.page;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.person;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.CalendarConnectionSummaryDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.ExpertiseDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.FinancialSummaryDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MarketplaceStatsDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MentorDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MentorListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.VerificationQueuesDto;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.ops.support.AdminOpsMapping;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.mentor.assessment.service.AssessmentIntegrityService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorTestStatus;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.NotificationRelatedEntityType;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.service.NotificationPort;
import com.mentormarketplace.user.model.AccountStatus;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import com.mentormarketplace.user.support.UserPhoneNumbers;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminMentorOpsService {

    private final MentorRepository mentorRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final MentorGoogleCalendarConnectionRepository calendarConnectionRepository;
    private final Optional<AssessmentIntegrityService> assessmentIntegrityService;
    private final AdminAuditService adminAuditService;
    private final NotificationPort notificationService;

    public AdminMentorOpsService(
            MentorRepository mentorRepository,
            UserRepository userRepository,
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            MentorGoogleCalendarConnectionRepository calendarConnectionRepository,
            Optional<AssessmentIntegrityService> assessmentIntegrityService,
            AdminAuditService adminAuditService,
            NotificationPort notificationService
    ) {
        this.mentorRepository = mentorRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.calendarConnectionRepository = calendarConnectionRepository;
        this.assessmentIntegrityService = assessmentIntegrityService != null
                ? assessmentIntegrityService
                : Optional.empty();
        this.adminAuditService = adminAuditService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MentorListItemDto> list(
            String search,
            String verificationStatus,
            String category,
            Boolean active,
            String testStatus,
            Boolean calendarConnected,
            BigDecimal minRating,
            BigDecimal maxRating,
            String sort,
            int page,
            int size
    ) {
        MentorTestStatus parsedTest = parseTestStatus(testStatus);
        Pageable pageable = PageRequest.of(page, Math.min(Math.max(size, 1), 100), parseSort(sort));
        Page<Mentor> result = mentorRepository.searchAdmin(
                AdminOpsMapping.blankToNull(search),
                AdminOpsMapping.blankToNull(verificationStatus),
                AdminOpsMapping.blankToNull(category),
                active,
                parsedTest,
                minRating,
                maxRating,
                pageable
        );
        List<MentorListItemDto> items = result.getContent().stream()
                .map(this::toListItem)
                .filter(item -> calendarConnected == null
                        || calendarConnected == item.calendarConnected())
                .toList();
        // When calendar filter applied post-query, totals may be approximate for that filter.
        if (calendarConnected != null) {
            return new PageResponse<>(items, page, size, items.size(), 1);
        }
        return new PageResponse<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public MentorDetailDto get(UUID mentorId) {
        Mentor mentor = mentorRepository.findByIdWithUserAndExpertise(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        User user = mentor.getUser();

        MarketplaceStatsDto marketplace = new MarketplaceStatsDto(
                bookingRepository.countByMentor_Id(mentorId),
                bookingRepository.countByMentor_IdAndStatus(mentorId, BookingStatus.completed),
                bookingRepository.countByMentor_IdAndStatus(mentorId, BookingStatus.cancelled),
                bookingRepository.countByMentor_IdAndStatus(mentorId, BookingStatus.mentor_no_show)
                        + bookingRepository.countByMentor_IdAndStatus(mentorId, BookingStatus.mentee_no_show)
        );

        FinancialSummaryDto financials = new FinancialSummaryDto(
                zeroIfNull(paymentRepository.sumAmountForMentor(mentorId, TERMINAL_PAID)),
                zeroIfNull(paymentRepository.sumPlatformFeeForMentor(mentorId, TERMINAL_PAID)),
                zeroIfNull(paymentRepository.sumMentorAmountForMentor(mentorId, TERMINAL_PAID))
        );

        CalendarConnectionSummaryDto calendar = calendarConnectionRepository.findByMentor_Id(mentorId)
                .map(c -> new CalendarConnectionSummaryDto(
                        c.getStatus() == GoogleCalendarConnectionStatus.CONNECTED,
                        c.getStatus().name(),
                        c.getGoogleEmail(),
                        c.getLastError()
                ))
                .orElse(new CalendarConnectionSummaryDto(false, "NONE", null, null));

        Object integrity = null;
        if (assessmentIntegrityService.isPresent()) {
            try {
                integrity = assessmentIntegrityService.get().getMentorIntegrity(mentorId);
            } catch (Exception ignored) {
                // Keep detail available even if integrity lookup fails.
            }
        }

        return new MentorDetailDto(
                mentor.getId(),
                person(user),
                mentor.getHeadline(),
                mentor.getBio(),
                mentor.getVerificationStatus(),
                mentor.getVerificationRejectReason(),
                mentor.isVerificationNeedsMoreInfo(),
                mentor.getVerificationInfoRequestNote(),
                mentor.getVerificationReviewedAt(),
                mentor.getTestStatus() != null ? mentor.getTestStatus().name() : null,
                mentor.getRating(),
                mentor.getHourlyRate(),
                mentor.getRecommendedHourlyRate(),
                mentor.getWalletBalance(),
                mentor.getLanguages() != null ? List.copyOf(mentor.getLanguages()) : List.of(),
                mentor.getExpertise() != null
                        ? mentor.getExpertise().stream()
                                .map(e -> new ExpertiseDto(e.getCategory(), e.getSubcategory()))
                                .toList()
                        : List.of(),
                mentor.getTotalSessions(),
                mentor.getOnboardingStatus(),
                mentor.getTeachingMode(),
                mentor.getModalities() != null ? List.copyOf(mentor.getModalities()) : List.of(),
                mentor.getTeachingExperienceYears(),
                mentor.getCity(),
                mentor.getGender(),
                marketplace,
                financials,
                calendar,
                integrity
        );
    }

    @Transactional
    public void suspend(UUID mentorId, String reason, AdminActor actor, String ip) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("reason is required");
        }
        Mentor mentor = mentorRepository.findByIdWithUserAndExpertise(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        User user = mentor.getUser();
        AccountStatus old = user.getAccountStatus();
        user.setAccountStatus(AccountStatus.SUSPENDED);
        userRepository.save(user);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "MENTOR_SUSPENDED",
                "MENTOR",
                mentorId.toString(),
                old != null ? old.name() : null,
                AccountStatus.SUSPENDED.name(),
                reason.trim(),
                ip
        );
    }

    @Transactional
    public void reactivate(UUID mentorId, AdminActor actor, String ip) {
        Mentor mentor = mentorRepository.findByIdWithUserAndExpertise(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        User user = mentor.getUser();
        AccountStatus old = user.getAccountStatus();
        user.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(user);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "MENTOR_REACTIVATED",
                "MENTOR",
                mentorId.toString(),
                old != null ? old.name() : null,
                AccountStatus.ACTIVE.name(),
                null,
                ip
        );
    }

    @Transactional(readOnly = true)
    public VerificationQueuesDto verificationQueues(String tab) {
        String t = tab == null ? "all" : tab.trim().toLowerCase();
        List<MentorListItemDto> pending = List.of();
        List<MentorListItemDto> approved = List.of();
        List<MentorListItemDto> rejected = List.of();
        List<MentorListItemDto> needsMoreInfo = List.of();

        if ("all".equals(t) || "pending".equals(t)) {
            pending = mentorRepository.findByVerificationStatusIgnoreCaseOrdered("UNDER_REVIEW")
                    .stream().map(this::toListItem).toList();
        }
        if ("all".equals(t) || "approved".equals(t)) {
            approved = mentorRepository.findByVerificationStatusIgnoreCaseOrdered("VERIFIED")
                    .stream().limit(100).map(this::toListItem).toList();
        }
        if ("all".equals(t) || "rejected".equals(t)) {
            rejected = mentorRepository.findByVerificationStatusIgnoreCaseOrdered("REJECTED")
                    .stream().limit(100).map(this::toListItem).toList();
        }
        if ("all".equals(t) || "needsMoreInfo".equalsIgnoreCase(t) || "needs_more_info".equals(t)) {
            needsMoreInfo = mentorRepository.findNeedsMoreInfo().stream().map(this::toListItem).toList();
        }
        return new VerificationQueuesDto(pending, approved, rejected, needsMoreInfo);
    }

    @Transactional
    public void requestMoreInfo(UUID mentorId, String note, AdminActor actor, String ip) {
        if (note == null || note.isBlank()) {
            throw new BadRequestException("note is required");
        }
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found"));
        mentor.setVerificationNeedsMoreInfo(true);
        mentor.setVerificationInfoRequestNote(note.trim());
        mentor.setVerificationReviewedAt(Instant.now());
        mentor.setVerificationReviewedByAdminId(actor.id());
        mentorRepository.save(mentor);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "MENTOR_INFO_REQUESTED",
                "MENTOR",
                mentorId.toString(),
                null,
                note.trim(),
                note.trim(),
                ip
        );
        try {
            if (mentor.getUser() != null) {
                notificationService.notify(NotificationDispatchRequest.builder(NotificationEventType.MENTOR_INFO_REQUIRED)
                        .recipients(mentor.getUser().getId())
                        .related(NotificationRelatedEntityType.MENTOR, mentor.getId())
                        .actionPath("/mentor-onboarding")
                        .var("infoRequestNote", note.trim())
                        .build());
            }
        } catch (Exception ignored) {
            // never block admin ops
        }
    }

    private MentorListItemDto toListItem(Mentor mentor) {
        User user = mentor.getUser();
        boolean connected = calendarConnectionRepository.existsByMentor_IdAndStatus(
                mentor.getId(),
                GoogleCalendarConnectionStatus.CONNECTED
        );
        return new MentorListItemDto(
                mentor.getId(),
                user != null ? user.getId() : null,
                user != null ? user.getFirstName() : null,
                user != null ? user.getLastName() : null,
                user != null ? user.getEmail() : null,
                user != null && UserPhoneNumbers.isRealPhone(user.getCountryCode())
                        ? user.getPhoneNumber() : null,
                user != null && UserPhoneNumbers.isRealPhone(user.getCountryCode())
                        ? user.getCountryCode() : null,
                mentor.getVerificationStatus(),
                user != null && user.getAccountStatus() != null ? user.getAccountStatus().name() : null,
                mentor.getTestStatus() != null ? mentor.getTestStatus().name() : null,
                mentor.getRating(),
                mentor.getHourlyRate(),
                categories(mentor),
                connected,
                mentor.getCreatedAt()
        );
    }

    private static MentorTestStatus parseTestStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return MentorTestStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid testStatus");
        }
    }

    private static Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sort.split(",");
        String field = parts[0].trim();
        Sort.Direction dir = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return switch (field) {
            case "rating", "hourlyRate", "updatedAt", "createdAt" -> Sort.by(dir, field);
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
