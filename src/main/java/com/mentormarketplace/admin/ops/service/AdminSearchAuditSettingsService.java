package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;

import com.mentormarketplace.admin.model.AdminAuditLog;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AdminSettingsDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AuditLogItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.BookingListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.GlobalSearchResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MenteeListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MentorListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.NotificationItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.OverviewAlertDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.SessionReportListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.TransactionListItemDto;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.ops.support.AdminOpsMapping;
import com.mentormarketplace.admin.repository.AdminAuditLogRepository;
import com.mentormarketplace.admin.repository.PortalAdminRepository;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.SessionReport;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.config.PaymentProperties;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.user.repository.UserRepository;
import com.mentormarketplace.user.support.UserPhoneNumbers;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminSearchAuditSettingsService {

    /**
     * MVP: synthetic notifications have no durable store. Read state is process-local only.
     * Real failed-notification persistence is Phase B.
     */
    private final ConcurrentHashMap<String, Boolean> notificationReadState = new ConcurrentHashMap<>();

    private final AdminOverviewService overviewService;
    private final MentorRepository mentorRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final SessionReportRepository sessionReportRepository;
    private final AdminBookingOpsService bookingOpsService;
    private final AdminAuditLogRepository auditLogRepository;
    private final PortalAdminRepository portalAdminRepository;
    private final PaymentProperties paymentProperties;

    public AdminSearchAuditSettingsService(
            AdminOverviewService overviewService,
            MentorRepository mentorRepository,
            UserRepository userRepository,
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            SessionReportRepository sessionReportRepository,
            AdminBookingOpsService bookingOpsService,
            AdminAuditLogRepository auditLogRepository,
            PortalAdminRepository portalAdminRepository,
            PaymentProperties paymentProperties
    ) {
        this.overviewService = overviewService;
        this.mentorRepository = mentorRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.sessionReportRepository = sessionReportRepository;
        this.bookingOpsService = bookingOpsService;
        this.auditLogRepository = auditLogRepository;
        this.portalAdminRepository = portalAdminRepository;
        this.paymentProperties = paymentProperties;
    }

    @Transactional(readOnly = true)
    public List<NotificationItemDto> notifications() {
        return overviewService.overview("30d", null, null).alerts().stream()
                .map(this::toNotification)
                .toList();
    }

    public void markNotificationRead(String id) {
        if (id != null && !id.isBlank()) {
            notificationReadState.put(id, true);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogItemDto> auditLog(
            UUID adminId,
            String action,
            String targetType,
            String targetId,
            String q,
            int page,
            int size
    ) {
        Page<AdminAuditLog> result = auditLogRepository.search(
                adminId,
                AdminOpsMapping.blankToNull(action),
                AdminOpsMapping.blankToNull(targetType),
                AdminOpsMapping.blankToNull(targetId),
                AdminOpsMapping.blankToNull(q),
                PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return new PageResponse<>(
                result.map(this::toAudit).getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public GlobalSearchResponse search(String q) {
        String query = q == null ? "" : q.trim();
        if (query.isEmpty()) {
            return new GlobalSearchResponse(List.of(), List.of(), List.of(), List.of(), List.of());
        }
        var limit = PageRequest.of(0, 5);

        List<MentorListItemDto> mentors = mentorRepository.searchQuick(query, limit).stream()
                .map(m -> new MentorListItemDto(
                        m.getId(),
                        m.getUser() != null ? m.getUser().getId() : null,
                        m.getUser() != null ? m.getUser().getFirstName() : null,
                        m.getUser() != null ? m.getUser().getLastName() : null,
                        m.getUser() != null ? m.getUser().getEmail() : null,
                        m.getUser() != null && UserPhoneNumbers.isRealPhone(m.getUser().getCountryCode())
                                ? m.getUser().getPhoneNumber() : null,
                        m.getUser() != null && UserPhoneNumbers.isRealPhone(m.getUser().getCountryCode())
                                ? m.getUser().getCountryCode() : null,
                        m.getVerificationStatus(),
                        m.getUser() != null && m.getUser().getAccountStatus() != null
                                ? m.getUser().getAccountStatus().name() : null,
                        m.getTestStatus() != null ? m.getTestStatus().name() : null,
                        m.getRating(),
                        m.getHourlyRate(),
                        AdminOpsMapping.categories(m),
                        false,
                        m.getCreatedAt()
                ))
                .toList();

        List<MenteeListItemDto> mentees = userRepository.searchMenteesQuick(query, limit).stream()
                .map(u -> new MenteeListItemDto(
                        u.getId(),
                        u.getFirstName(),
                        u.getLastName(),
                        u.getEmail(),
                        UserPhoneNumbers.isRealPhone(u.getCountryCode()) ? u.getPhoneNumber() : null,
                        UserPhoneNumbers.isRealPhone(u.getCountryCode()) ? u.getCountryCode() : null,
                        u.getAccountStatus() != null ? u.getAccountStatus().name() : null,
                        u.getCreatedAt()
                ))
                .toList();

        List<BookingListItemDto> bookings = bookingRepository.searchQuick(query, limit).stream()
                .map(b -> {
                    Payment latest = paymentRepository.findTopByBooking_IdOrderByCreatedAtDesc(b.getId()).orElse(null);
                    return bookingOpsService.toListItem(b, latest);
                })
                .toList();

        List<TransactionListItemDto> payments = paymentRepository.searchQuick(query, limit).stream()
                .map(p -> new TransactionListItemDto(
                        p.getId(),
                        p.getPaymentReference(),
                        p.getStatus() != null ? p.getStatus().name() : null,
                        p.getAmount(),
                        p.getPlatformFeeAmount(),
                        p.getMentorAmount(),
                        null,
                        false,
                        BigDecimal.ZERO,
                        p.getCurrency(),
                        p.getBooking() != null ? p.getBooking().getId() : null,
                        p.getLearningPackagePurchase() != null ? p.getLearningPackagePurchase().getId() : null,
                        null,
                        null,
                        p.getConfirmedAt(),
                        p.getCreatedAt()
                ))
                .toList();

        List<SessionReportListItemDto> reports = sessionReportRepository.searchQuick(query, limit).stream()
                .map(r -> new SessionReportListItemDto(
                        r.getId(),
                        r.getBooking() != null ? r.getBooking().getId() : null,
                        r.getCategory() != null ? r.getCategory().name() : null,
                        r.getStatus() != null ? r.getStatus().name() : null,
                        r.getPriority() != null ? r.getPriority().name() : null,
                        r.getAssignedAdminId(),
                        r.getAssignedAdminUsername(),
                        displayName(r.getReporter()),
                        r.getCreatedAt(),
                        r.getUpdatedAt()
                ))
                .toList();

        return new GlobalSearchResponse(mentors, mentees, bookings, payments, reports);
    }

    @Transactional(readOnly = true)
    public AdminSettingsDto settings(AdminActor actor) {
        var admin = portalAdminRepository.findById(actor.id()).orElse(null);
        return new AdminSettingsDto(
                actor.id(),
                actor.username(),
                admin != null && admin.getKind() != null ? admin.getKind().name() : null,
                paymentProperties.platformFeePercent(),
                "INR"
        );
    }

    private NotificationItemDto toNotification(OverviewAlertDto alert) {
        boolean read = Boolean.TRUE.equals(notificationReadState.get(alert.id()));
        return new NotificationItemDto(
                alert.id(),
                alert.severity(),
                alert.message(),
                alert.count(),
                alert.href(),
                read,
                "Synthetic from operational alerts. Durable failed-notification persistence is Phase B."
        );
    }

    private AuditLogItemDto toAudit(AdminAuditLog a) {
        return new AuditLogItemDto(
                a.getId(),
                a.getCreatedAt(),
                a.getAdminId(),
                a.getAdminUsername(),
                a.getAction(),
                a.getTargetType(),
                a.getTargetId(),
                a.getOldValue(),
                a.getNewValue(),
                a.getReason(),
                a.getSourceIp()
        );
    }
}
