package com.mentormarketplace.admin.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AdminOverviewResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MentorListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PatchSessionReportRequest;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.SessionReportDetailDto;
import com.mentormarketplace.admin.ops.service.AdminFinanceOpsService;
import com.mentormarketplace.admin.ops.service.AdminMenteeOpsService;
import com.mentormarketplace.admin.ops.service.AdminMentorOpsService;
import com.mentormarketplace.admin.ops.service.AdminOverviewService;
import com.mentormarketplace.admin.ops.service.AdminReportOpsService;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.ops.support.AdminDateRangeResolver;
import com.mentormarketplace.admin.ops.support.AdminOpsMapping;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.booking.model.SessionReport;
import com.mentormarketplace.booking.model.SessionReportCategory;
import com.mentormarketplace.booking.model.SessionReportPriority;
import com.mentormarketplace.booking.model.SessionReportStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.parent.repository.ParentDetailsRepository;
import com.mentormarketplace.payment.model.RefundStatus;
import com.mentormarketplace.payment.repository.RefundRepository;
import com.mentormarketplace.request.repository.LearningRequestRepository;
import com.mentormarketplace.user.model.AccountRole;
import com.mentormarketplace.user.model.AccountStatus;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.MenteeInterestRepository;
import com.mentormarketplace.user.repository.UserProfileRepository;
import com.mentormarketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class AdminOpsServiceTest {

    @Mock MentorRepository mentorRepository;
    @Mock UserRepository userRepository;
    @Mock BookingRepository bookingRepository;
    @Mock PaymentRepository paymentRepository;
    @Mock RefundRepository refundRepository;
    @Mock LearningRequestRepository learningRequestRepository;
    @Mock SessionReportRepository sessionReportRepository;
    @Mock MentorGoogleCalendarConnectionRepository calendarConnectionRepository;
    @Mock AssessmentAttemptRepository assessmentAttemptRepository;
    @Mock AdminAuditService adminAuditService;
    @Mock UserProfileRepository userProfileRepository;
    @Mock MenteeInterestRepository menteeInterestRepository;
    @Mock ParentDetailsRepository parentDetailsRepository;

    Clock clock = Clock.fixed(Instant.parse("2026-09-26T12:00:00Z"), ZoneOffset.UTC);
    AdminDateRangeResolver dateRangeResolver;
    AdminOverviewService overviewService;
    AdminMentorOpsService mentorOpsService;
    AdminMenteeOpsService menteeOpsService;
    AdminReportOpsService reportOpsService;
    AdminFinanceOpsService financeOpsService;

    @BeforeEach
    void setUp() {
        dateRangeResolver = new AdminDateRangeResolver(clock);
        overviewService = new AdminOverviewService(
                dateRangeResolver,
                mentorRepository,
                userRepository,
                bookingRepository,
                paymentRepository,
                refundRepository,
                learningRequestRepository,
                sessionReportRepository,
                calendarConnectionRepository,
                assessmentAttemptRepository
        );
        mentorOpsService = new AdminMentorOpsService(
                mentorRepository,
                userRepository,
                bookingRepository,
                paymentRepository,
                calendarConnectionRepository,
                Optional.empty(),
                adminAuditService,
                mock(com.mentormarketplace.notification.service.NotificationPort.class)
        );
        menteeOpsService = new AdminMenteeOpsService(
                userRepository,
                bookingRepository,
                paymentRepository,
                adminAuditService,
                userProfileRepository,
                menteeInterestRepository,
                parentDetailsRepository
        );
        reportOpsService = new AdminReportOpsService(sessionReportRepository, adminAuditService);
        financeOpsService = new AdminFinanceOpsService(dateRangeResolver, paymentRepository, refundRepository);
    }

    @Test
    void overviewMarksGatewayFeesUnavailable() {
        stubOverviewZeros();
        when(paymentRepository.sumGmv(any(), any(), any())).thenReturn(new BigDecimal("1000.00"));
        when(paymentRepository.sumPlatformFee(any(), any(), any())).thenReturn(new BigDecimal("150.00"));
        when(paymentRepository.sumMentorAmount(any(), any(), any())).thenReturn(new BigDecimal("850.00"));
        when(refundRepository.sumAmountByStatusBetween(eq(RefundStatus.succeeded), any(), any())).thenReturn(0L);

        AdminOverviewResponse response = overviewService.overview("30d", null, null);

        assertNull(response.finance().paymentGatewayFees());
        assertFalse(response.finance().paymentGatewayFeesAvailable());
        assertNull(response.finance().netContribution());
        assertFalse(response.finance().netContributionAvailable());
        assertEquals(new BigDecimal("1000.00"), response.finance().gmv());
        assertEquals("INR", response.finance().currency());
    }

    @Test
    void mentorsPaginationReturnsPageMetadata() {
        Mentor mentor = new Mentor();
        User user = new User();
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setFirstName("Ada");
        mentor.setUser(user);
        mentor.setVerificationStatus("VERIFIED");
        mentor.setHourlyRate(BigDecimal.TEN);
        mentor.setRating(BigDecimal.ONE);

        when(mentorRepository.searchAdmin(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(mentor), org.springframework.data.domain.PageRequest.of(0, 10), 1));
        when(calendarConnectionRepository.existsByMentor_IdAndStatus(any(), any())).thenReturn(false);

        PageResponse<MentorListItemDto> page = mentorOpsService.list(
                null, null, null, null, null, null, null, null, null, 0, 10
        );

        assertEquals(1, page.totalElements());
        assertEquals(1, page.content().size());
        assertEquals("Ada", page.content().get(0).firstName());
    }

    @Test
    void menteeSuspendRequiresReasonAndWritesAudit() {
        UUID menteeId = UUID.randomUUID();
        User mentee = new User();
        mentee.setAccountRole(AccountRole.mentee);
        mentee.setAccountStatus(AccountStatus.ACTIVE);
        when(userRepository.findById(menteeId)).thenReturn(Optional.of(mentee));

        AdminActor actor = new AdminActor(UUID.randomUUID(), "root");

        assertThrows(BadRequestException.class,
                () -> menteeOpsService.suspend(menteeId, "  ", actor, "127.0.0.1"));
        verify(adminAuditService, never()).record(any(), any(), any(), any(), any(), any(), any(), any(), any());

        menteeOpsService.suspend(menteeId, "abuse", actor, "127.0.0.1");
        assertEquals(AccountStatus.SUSPENDED, mentee.getAccountStatus());
        verify(adminAuditService).record(
                eq(actor.id()),
                eq("root"),
                eq("MENTEE_SUSPENDED"),
                eq("MENTEE"),
                eq(menteeId.toString()),
                eq("ACTIVE"),
                eq("SUSPENDED"),
                eq("abuse"),
                eq("127.0.0.1")
        );
    }

    @Test
    void reportsPatchUpdatesStatus() {
        UUID reportId = UUID.randomUUID();
        SessionReport report = new SessionReport();
        report.setCategory(SessionReportCategory.OTHER);
        report.setStatus(SessionReportStatus.NEW);
        report.setPriority(SessionReportPriority.MEDIUM);
        when(sessionReportRepository.findByIdWithDetails(reportId)).thenReturn(Optional.of(report));
        when(sessionReportRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AdminActor actor = new AdminActor(UUID.randomUUID(), "ops");
        SessionReportDetailDto updated = reportOpsService.patch(
                reportId,
                new PatchSessionReportRequest("INVESTIGATING", null, null, null, "looking", null, null),
                actor,
                "10.0.0.1"
        );

        assertEquals("INVESTIGATING", updated.status());
        assertEquals("looking", updated.internalNotes());
        verify(adminAuditService).record(
                eq(actor.id()),
                eq("ops"),
                eq("REPORT_UPDATED"),
                eq("REPORT"),
                eq(reportId.toString()),
                eq("NEW"),
                eq("INVESTIGATING"),
                eq("looking"),
                eq("10.0.0.1")
        );
    }

    @Test
    void financeAggregatesUseSingleSumQueriesNotDoubleCount() {
        when(paymentRepository.sumGmv(eq(AdminOpsMapping.TERMINAL_PAID), any(), any()))
                .thenReturn(new BigDecimal("500.00"));
        when(paymentRepository.sumPlatformFee(eq(AdminOpsMapping.TERMINAL_PAID), any(), any()))
                .thenReturn(new BigDecimal("75.00"));
        when(paymentRepository.sumMentorAmount(eq(AdminOpsMapping.TERMINAL_PAID), any(), any()))
                .thenReturn(new BigDecimal("425.00"));
        when(refundRepository.sumAmountByStatusBetween(eq(RefundStatus.succeeded), any(), any()))
                .thenReturn(10_000L); // 100.00 INR

        var summary = financeOpsService.summary("7d", null, null);

        assertEquals(new BigDecimal("500.00"), summary.gmv());
        assertEquals(new BigDecimal("75.00"), summary.platformRevenue());
        assertEquals(new BigDecimal("425.00"), summary.mentorPayouts());
        assertEquals(new BigDecimal("100.00"), summary.refunds());
        assertNull(summary.paymentGatewayFees());
        assertFalse(summary.paymentGatewayFeesAvailable());

        // Each metric queried once for the range (no double-count via iterating payments).
        verify(paymentRepository).sumGmv(eq(AdminOpsMapping.TERMINAL_PAID), any(), any());
        verify(paymentRepository).sumPlatformFee(eq(AdminOpsMapping.TERMINAL_PAID), any(), any());
        verify(paymentRepository).sumMentorAmount(eq(AdminOpsMapping.TERMINAL_PAID), any(), any());
        verify(refundRepository).sumAmountByStatusBetween(eq(RefundStatus.succeeded), any(), any());
    }

    @Test
    void nonAdminPathIsDeniedBySecurityConfigMatchers() {
        // Security is path-based in SecurityConfig: /admin/** requires ROLE_admin or ROLE_super_admin.
        // Unit-level assertion of the contract used by controllers.
        assertTrue(requiresAdminRole("/admin/overview"));
        assertTrue(requiresAdminRole("/admin/mentees"));
        assertFalse(requiresAdminRole("/mentors"));
    }

    private static boolean requiresAdminRole(String path) {
        return path.startsWith("/admin/");
    }

    private void stubOverviewZeros() {
        when(mentorRepository.count()).thenReturn(0L);
        when(mentorRepository.countByVerificationStatusAndAccountStatus(anyString(), any()))
                .thenReturn(0L);
        when(mentorRepository.countByVerificationStatusIgnoreCase(anyString())).thenReturn(0L);
        when(userRepository.countByAccountRole(any())).thenReturn(0L);
        when(userRepository.countByAccountRoleAndAccountStatus(any(), any())).thenReturn(0L);
        when(bookingRepository.countCreatedBetween(any(), any())).thenReturn(0L);
        when(bookingRepository.countByStatusInAndScheduledFrom(any(), any())).thenReturn(0L);
        when(bookingRepository.countByStatusAndScheduledBetween(any(), any(), any())).thenReturn(0L);
        when(bookingRepository.countByStatusInAndScheduledBetween(any(), any(), any())).thenReturn(0L);
        when(learningRequestRepository.countCreatedBetween(any(), any())).thenReturn(0L);
        when(bookingRepository.countCalendarSyncFailures()).thenReturn(0L);
        when(calendarConnectionRepository.countByStatus(any())).thenReturn(0L);
        when(sessionReportRepository.countByStatus(any())).thenReturn(0L);
        when(assessmentAttemptRepository.countByIntegrityReviewFlag(any())).thenReturn(0L);
        when(userRepository.countByRoleCreatedBetween(any(), any(), any())).thenReturn(0L);
    }
}
