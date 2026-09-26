package com.mentormarketplace.admin.ops.controller;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AdminOverviewResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AdminSettingsDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AssessmentAttemptAdminDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AuditLogItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.BookingDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.BookingListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.CalendarOpsResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.CategoryAggregateDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.FinanceSummaryDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.GlobalSearchResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MenteeDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MenteeListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MentorDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MentorListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.NotificationItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PackagePurchaseListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PackagesSummaryResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PatchSessionReportRequest;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.ReasonRequest;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.RequestInfoRequest;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.SessionReportDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.SessionReportListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.TransactionListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.VerificationQueuesDto;
import com.mentormarketplace.admin.ops.service.AdminAssessmentOpsService;
import com.mentormarketplace.admin.ops.service.AdminBookingOpsService;
import com.mentormarketplace.admin.ops.service.AdminCalendarCategoryOpsService;
import com.mentormarketplace.admin.ops.service.AdminFinanceOpsService;
import com.mentormarketplace.admin.ops.service.AdminMenteeOpsService;
import com.mentormarketplace.admin.ops.service.AdminMentorOpsService;
import com.mentormarketplace.admin.ops.service.AdminOverviewService;
import com.mentormarketplace.admin.ops.service.AdminPackageOpsService;
import com.mentormarketplace.admin.ops.service.AdminReportOpsService;
import com.mentormarketplace.admin.ops.service.AdminSearchAuditSettingsService;
import com.mentormarketplace.admin.ops.support.AdminActorResolver;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.booking.model.Booking;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class AdminOpsController {

    private final AdminOverviewService overviewService;
    private final AdminMentorOpsService mentorOpsService;
    private final AdminMenteeOpsService menteeOpsService;
    private final AdminBookingOpsService bookingOpsService;
    private final AdminFinanceOpsService financeOpsService;
    private final AdminReportOpsService reportOpsService;
    private final AdminPackageOpsService packageOpsService;
    private final AdminCalendarCategoryOpsService calendarCategoryOpsService;
    private final AdminAssessmentOpsService assessmentOpsService;
    private final AdminSearchAuditSettingsService searchAuditSettingsService;
    private final AdminActorResolver actorResolver;

    public AdminOpsController(
            AdminOverviewService overviewService,
            AdminMentorOpsService mentorOpsService,
            AdminMenteeOpsService menteeOpsService,
            AdminBookingOpsService bookingOpsService,
            AdminFinanceOpsService financeOpsService,
            AdminReportOpsService reportOpsService,
            AdminPackageOpsService packageOpsService,
            AdminCalendarCategoryOpsService calendarCategoryOpsService,
            AdminAssessmentOpsService assessmentOpsService,
            AdminSearchAuditSettingsService searchAuditSettingsService,
            AdminActorResolver actorResolver
    ) {
        this.overviewService = overviewService;
        this.mentorOpsService = mentorOpsService;
        this.menteeOpsService = menteeOpsService;
        this.bookingOpsService = bookingOpsService;
        this.financeOpsService = financeOpsService;
        this.reportOpsService = reportOpsService;
        this.packageOpsService = packageOpsService;
        this.calendarCategoryOpsService = calendarCategoryOpsService;
        this.assessmentOpsService = assessmentOpsService;
        this.searchAuditSettingsService = searchAuditSettingsService;
        this.actorResolver = actorResolver;
    }

    @GetMapping("/overview")
    public AdminOverviewResponse overview(
            @RequestParam(defaultValue = "30d") String range,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return overviewService.overview(range, from, to);
    }

    @GetMapping("/mentors")
    public PageResponse<MentorListItemDto> mentors(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String verificationStatus,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String testStatus,
            @RequestParam(required = false) Boolean calendarConnected,
            @RequestParam(required = false) BigDecimal minRating,
            @RequestParam(required = false) BigDecimal maxRating,
            @RequestParam(required = false) String sort
    ) {
        return mentorOpsService.list(
                search, verificationStatus, category, active, testStatus,
                calendarConnected, minRating, maxRating, sort, page, size
        );
    }

    @GetMapping("/mentors/{id}")
    public MentorDetailDto mentor(@PathVariable UUID id) {
        return mentorOpsService.get(id);
    }

    @PostMapping("/mentors/{id}/suspend")
    public ResponseEntity<Void> suspendMentor(
            @PathVariable UUID id,
            @RequestBody(required = false) ReasonRequest body,
            HttpServletRequest request
    ) {
        AdminActor actor = actorResolver.requireActor();
        mentorOpsService.suspend(id, body != null ? body.reason() : null, actor, clientIp(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mentors/{id}/reactivate")
    public ResponseEntity<Void> reactivateMentor(@PathVariable UUID id, HttpServletRequest request) {
        AdminActor actor = actorResolver.requireActor();
        mentorOpsService.reactivate(id, actor, clientIp(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mentees")
    public PageResponse<MenteeListItemDto> mentees(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String accountStatus
    ) {
        return menteeOpsService.list(search, accountStatus, page, size);
    }

    @GetMapping("/mentees/{id}")
    public MenteeDetailDto mentee(@PathVariable UUID id) {
        return menteeOpsService.get(id);
    }

    @PostMapping("/mentees/{id}/suspend")
    public ResponseEntity<Void> suspendMentee(
            @PathVariable UUID id,
            @RequestBody(required = false) ReasonRequest body,
            HttpServletRequest request
    ) {
        AdminActor actor = actorResolver.requireActor();
        menteeOpsService.suspend(id, body != null ? body.reason() : null, actor, clientIp(request));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mentees/{id}/reactivate")
    public ResponseEntity<Void> reactivateMentee(@PathVariable UUID id, HttpServletRequest request) {
        AdminActor actor = actorResolver.requireActor();
        menteeOpsService.reactivate(id, actor, clientIp(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/bookings")
    public PageResponse<BookingListItemDto> bookings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID mentorId,
            @RequestParam(required = false) UUID menteeId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String calendarSyncStatus,
            @RequestParam(required = false) String paymentStatus
    ) {
        return bookingOpsService.list(
                status, mentorId, menteeId, from, to, category, calendarSyncStatus, paymentStatus, page, size
        );
    }

    @GetMapping("/bookings/{id}")
    public BookingDetailDto booking(@PathVariable UUID id) {
        return bookingOpsService.get(id);
    }

    @GetMapping("/finance/summary")
    public FinanceSummaryDto financeSummary(
            @RequestParam(defaultValue = "30d") String range,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return financeOpsService.summary(range, from, to);
    }

    @GetMapping("/finance/transactions")
    public PageResponse<TransactionListItemDto> transactions(
            @RequestParam(required = false) String range,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return financeOpsService.transactions(range, from, to, status, page, size);
    }

    @GetMapping("/verification")
    public VerificationQueuesDto verification(@RequestParam(required = false) String tab) {
        return mentorOpsService.verificationQueues(tab);
    }

    @PostMapping("/kyc/mentors/{id}/request-info")
    public ResponseEntity<Void> requestMentorInfo(
            @PathVariable UUID id,
            @RequestBody(required = false) RequestInfoRequest body,
            HttpServletRequest request
    ) {
        AdminActor actor = actorResolver.requireActor();
        mentorOpsService.requestMoreInfo(id, body != null ? body.note() : null, actor, clientIp(request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/assessments")
    public PageResponse<AssessmentAttemptAdminDto> assessments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String integrityFlag,
            @RequestParam(required = false) String assessmentType,
            @RequestParam(required = false) UUID mentorId
    ) {
        return assessmentOpsService.list(integrityFlag, assessmentType, mentorId, page, size);
    }

    @GetMapping("/reports")
    public PageResponse<SessionReportListItemDto> reports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) UUID assignedAdminId
    ) {
        return reportOpsService.list(status, priority, assignedAdminId, page, size);
    }

    @GetMapping("/reports/{id}")
    public SessionReportDetailDto report(@PathVariable UUID id) {
        return reportOpsService.get(id);
    }

    @PatchMapping("/reports/{id}")
    public SessionReportDetailDto patchReport(
            @PathVariable UUID id,
            @RequestBody PatchSessionReportRequest body,
            HttpServletRequest request
    ) {
        AdminActor actor = actorResolver.requireActor();
        return reportOpsService.patch(id, body, actor, clientIp(request));
    }

    @GetMapping("/packages/summary")
    public PackagesSummaryResponse packagesSummary() {
        return packageOpsService.summary();
    }

    @GetMapping("/packages")
    public PageResponse<PackagePurchaseListItemDto> packages(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String packageType,
            @RequestParam(required = false) String status
    ) {
        return packageOpsService.list(packageType, status, page, size);
    }

    @GetMapping("/categories")
    public List<CategoryAggregateDto> categories() {
        return calendarCategoryOpsService.categories();
    }

    @GetMapping("/calendar")
    public CalendarOpsResponse calendar() {
        return calendarCategoryOpsService.calendarOverview();
    }

    @PostMapping("/calendar/bookings/{id}/retry-sync")
    public ResponseEntity<?> retryCalendarSync(@PathVariable UUID id, HttpServletRequest request) {
        AdminActor actor = actorResolver.requireActor();
        Booking booking = calendarCategoryOpsService.retrySync(id, actor, clientIp(request));
        return ResponseEntity.ok(Map.of(
                "bookingId", booking.getId(),
                "calendarSyncStatus", booking.getCalendarSyncStatus() != null
                        ? booking.getCalendarSyncStatus().name() : null,
                "meetingUrl", booking.getMeetingUrl()
        ));
    }

    @PostMapping("/calendar/issues/{id}/resolve")
    public ResponseEntity<Void> resolveCalendarIssue(
            @PathVariable UUID id,
            @RequestBody(required = false) ReasonRequest body,
            HttpServletRequest request
    ) {
        AdminActor actor = actorResolver.requireActor();
        calendarCategoryOpsService.resolveIssue(
                id,
                body != null ? body.reason() : "resolved",
                actor,
                clientIp(request)
        );
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notifications")
    public List<NotificationItemDto> notifications() {
        return searchAuditSettingsService.notifications();
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<Void> markNotificationRead(@PathVariable String id) {
        searchAuditSettingsService.markNotificationRead(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/audit-log")
    public PageResponse<AuditLogItemDto> auditLog(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) UUID adminId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String targetId,
            @RequestParam(required = false) String q
    ) {
        return searchAuditSettingsService.auditLog(adminId, action, targetType, targetId, q, page, size);
    }

    @GetMapping("/search")
    public GlobalSearchResponse search(@RequestParam String q) {
        return searchAuditSettingsService.search(q);
    }

    @GetMapping("/settings")
    public AdminSettingsDto settings() {
        return searchAuditSettingsService.settings(actorResolver.requireActor());
    }

    private static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
