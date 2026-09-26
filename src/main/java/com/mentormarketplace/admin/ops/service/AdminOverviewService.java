package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.TERMINAL_PAID;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AdminOverviewResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.OverviewAlertDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.OverviewFinanceDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.OverviewMarketplaceDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.OverviewTrendsDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.OverviewUsersDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.RangeDto;
import com.mentormarketplace.admin.ops.support.AdminDateRangeResolver;
import com.mentormarketplace.admin.ops.support.AdminDateRangeResolver.DateRange;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.SessionReportStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityReviewFlag;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.payment.model.RefundStatus;
import com.mentormarketplace.payment.repository.RefundRepository;
import com.mentormarketplace.request.repository.LearningRequestRepository;
import com.mentormarketplace.user.model.AccountRole;
import com.mentormarketplace.user.model.AccountStatus;
import com.mentormarketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminOverviewService {

    private final AdminDateRangeResolver dateRangeResolver;
    private final MentorRepository mentorRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final LearningRequestRepository learningRequestRepository;
    private final SessionReportRepository sessionReportRepository;
    private final MentorGoogleCalendarConnectionRepository calendarConnectionRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;

    public AdminOverviewService(
            AdminDateRangeResolver dateRangeResolver,
            MentorRepository mentorRepository,
            UserRepository userRepository,
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            LearningRequestRepository learningRequestRepository,
            SessionReportRepository sessionReportRepository,
            MentorGoogleCalendarConnectionRepository calendarConnectionRepository,
            AssessmentAttemptRepository assessmentAttemptRepository
    ) {
        this.dateRangeResolver = dateRangeResolver;
        this.mentorRepository = mentorRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.learningRequestRepository = learningRequestRepository;
        this.sessionReportRepository = sessionReportRepository;
        this.calendarConnectionRepository = calendarConnectionRepository;
        this.assessmentAttemptRepository = assessmentAttemptRepository;
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse overview(String range, Instant from, Instant to) {
        DateRange dr = dateRangeResolver.resolve(range, from, to);
        Instant now = Instant.now();
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        Instant todayStart = today.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant tomorrowStart = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        OverviewUsersDto users = new OverviewUsersDto(
                mentorRepository.count(),
                mentorRepository.countByVerificationStatusAndAccountStatus("VERIFIED", AccountStatus.ACTIVE),
                mentorRepository.countByVerificationStatusIgnoreCase("UNDER_REVIEW"),
                userRepository.countByAccountRole(AccountRole.mentee),
                userRepository.countByAccountRoleAndAccountStatus(AccountRole.mentee, AccountStatus.ACTIVE)
        );

        long noShows = bookingRepository.countByStatusInAndScheduledBetween(
                List.of(BookingStatus.mentor_no_show, BookingStatus.mentee_no_show),
                dr.from(),
                dr.toExclusive()
        );

        OverviewMarketplaceDto marketplace = new OverviewMarketplaceDto(
                bookingRepository.countCreatedBetween(todayStart, tomorrowStart),
                bookingRepository.countByStatusInAndScheduledFrom(
                        List.of(BookingStatus.confirmed, BookingStatus.started),
                        now
                ),
                bookingRepository.countByStatusAndScheduledBetween(
                        BookingStatus.completed, dr.from(), dr.toExclusive()
                ),
                bookingRepository.countByStatusAndScheduledBetween(
                        BookingStatus.cancelled, dr.from(), dr.toExclusive()
                ),
                noShows,
                learningRequestRepository.countCreatedBetween(dr.from(), dr.toExclusive())
        );

        BigDecimal gmv = paymentRepository.sumGmv(TERMINAL_PAID, dr.from(), dr.toExclusive());
        BigDecimal platformRevenue = paymentRepository.sumPlatformFee(TERMINAL_PAID, dr.from(), dr.toExclusive());
        BigDecimal mentorPayouts = paymentRepository.sumMentorAmount(TERMINAL_PAID, dr.from(), dr.toExclusive());
        Long refundPaise = refundRepository.sumAmountByStatusBetween(
                RefundStatus.succeeded, dr.from(), dr.toExclusive()
        );
        BigDecimal refunds = BigDecimal.valueOf(refundPaise == null ? 0L : refundPaise)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        OverviewFinanceDto finance = new OverviewFinanceDto(
                gmv,
                platformRevenue,
                mentorPayouts,
                null,
                false,
                refunds,
                null,
                false,
                "INR"
        );

        List<OverviewAlertDto> alerts = buildAlerts();
        OverviewTrendsDto trends = buildTrends(dr);

        return new AdminOverviewResponse(
                new RangeDto(dr.key(), dr.from(), dr.toExclusive(), dr.labels()),
                users,
                marketplace,
                finance,
                alerts,
                trends
        );
    }

    private List<OverviewAlertDto> buildAlerts() {
        List<OverviewAlertDto> alerts = new ArrayList<>();
        long pendingKyc = mentorRepository.countByVerificationStatusIgnoreCase("UNDER_REVIEW");
        if (pendingKyc > 0) {
            alerts.add(new OverviewAlertDto(
                    "pending-kyc",
                    "warning",
                    "Mentors awaiting KYC / verification review",
                    pendingKyc,
                    "/admin/verification?tab=pending",
                    "verificationStatus=UNDER_REVIEW"
            ));
        }
        long syncFailures = bookingRepository.countCalendarSyncFailures();
        if (syncFailures > 0) {
            alerts.add(new OverviewAlertDto(
                    "calendar-sync-failed",
                    "error",
                    "Bookings with failed calendar sync",
                    syncFailures,
                    "/admin/calendar",
                    "calendarSyncStatus=FAILED"
            ));
        }
        long reauth = calendarConnectionRepository.countByStatus(GoogleCalendarConnectionStatus.REQUIRES_REAUTH);
        if (reauth > 0) {
            alerts.add(new OverviewAlertDto(
                    "calendar-reauth",
                    "warning",
                    "Mentor calendar connections requiring re-auth",
                    reauth,
                    "/admin/calendar",
                    "status=REQUIRES_REAUTH"
            ));
        }
        long newReports = sessionReportRepository.countByStatus(SessionReportStatus.NEW);
        if (newReports > 0) {
            alerts.add(new OverviewAlertDto(
                    "new-reports",
                    "warning",
                    "New session reports awaiting triage",
                    newReports,
                    "/admin/reports?status=NEW",
                    "status=NEW"
            ));
        }
        long integrity = assessmentAttemptRepository.countByIntegrityReviewFlag(AssessmentIntegrityReviewFlag.REVIEW);
        if (integrity > 0) {
            alerts.add(new OverviewAlertDto(
                    "integrity-review",
                    "warning",
                    "Assessment attempts flagged for integrity review",
                    integrity,
                    "/admin/assessments?integrityFlag=REVIEW",
                    "integrityReviewFlag=REVIEW"
            ));
        }
        return alerts;
    }

    private OverviewTrendsDto buildTrends(DateRange dr) {
        List<Long> newMentors = new ArrayList<>();
        List<Long> newMentees = new ArrayList<>();
        List<Long> bookings = new ArrayList<>();
        List<Long> completed = new ArrayList<>();
        List<BigDecimal> gmvSeries = new ArrayList<>();
        List<BigDecimal> revenueSeries = new ArrayList<>();

        for (String label : dr.labels()) {
            LocalDate day = LocalDate.parse(label);
            Instant dayStart = day.atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant dayEnd = day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

            // Mentors created that day (approx via user role mentor createdAt — mentors share user createdAt)
            newMentors.add(userRepository.countByRoleCreatedBetween(AccountRole.mentor, dayStart, dayEnd));
            newMentees.add(userRepository.countByRoleCreatedBetween(AccountRole.mentee, dayStart, dayEnd));
            bookings.add(bookingRepository.countCreatedBetween(dayStart, dayEnd));
            completed.add(bookingRepository.countByStatusAndScheduledBetween(
                    BookingStatus.completed, dayStart, dayEnd
            ));
            gmvSeries.add(paymentRepository.sumGmv(TERMINAL_PAID, dayStart, dayEnd));
            revenueSeries.add(paymentRepository.sumPlatformFee(TERMINAL_PAID, dayStart, dayEnd));
        }

        return new OverviewTrendsDto(
                dr.labels(),
                newMentors,
                newMentees,
                bookings,
                completed,
                gmvSeries,
                revenueSeries
        );
    }
}
