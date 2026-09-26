package com.mentormarketplace.admin.ops.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AdminOpsDtos {

    private AdminOpsDtos() {
    }

    public record RangeDto(String key, Instant from, Instant to, List<String> labels) {
    }

    public record OverviewUsersDto(
            long totalMentors,
            long activeMentors,
            long pendingMentorApprovals,
            long totalMentees,
            long activeMentees
    ) {
    }

    public record OverviewMarketplaceDto(
            long bookingsToday,
            long upcomingSessions,
            long completedSessions,
            long cancelledSessions,
            long noShows,
            long newMentorshipRequests
    ) {
    }

    public record OverviewFinanceDto(
            BigDecimal gmv,
            BigDecimal platformRevenue,
            BigDecimal mentorPayouts,
            BigDecimal paymentGatewayFees,
            boolean paymentGatewayFeesAvailable,
            BigDecimal refunds,
            BigDecimal netContribution,
            boolean netContributionAvailable,
            String currency
    ) {
    }

    public record OverviewAlertDto(
            String id,
            String severity,
            String message,
            long count,
            String href,
            String filterHint
    ) {
    }

    public record OverviewTrendsDto(
            List<String> labels,
            List<Long> newMentors,
            List<Long> newMentees,
            List<Long> bookings,
            List<Long> completedSessions,
            List<BigDecimal> gmv,
            List<BigDecimal> platformRevenue
    ) {
    }

    public record AdminOverviewResponse(
            RangeDto range,
            OverviewUsersDto users,
            OverviewMarketplaceDto marketplace,
            OverviewFinanceDto finance,
            List<OverviewAlertDto> alerts,
            OverviewTrendsDto trends
    ) {
    }

    public record PageResponse<T>(
            List<T> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    public record PersonSummaryDto(
            UUID id,
            String firstName,
            String lastName,
            String email,
            String accountStatus,
            String phoneCountryCode,
            String phoneNumber
    ) {
    }

    public record MentorListItemDto(
            UUID id,
            UUID userId,
            String firstName,
            String lastName,
            String email,
            String phoneNumber,
            String phoneCountryCode,
            String verificationStatus,
            String accountStatus,
            String testStatus,
            BigDecimal rating,
            BigDecimal hourlyRate,
            List<String> categories,
            boolean calendarConnected,
            Instant createdAt
    ) {
    }

    public record MentorDetailDto(
            UUID id,
            PersonSummaryDto user,
            String headline,
            String bio,
            String verificationStatus,
            String verificationRejectReason,
            boolean verificationNeedsMoreInfo,
            String verificationInfoRequestNote,
            Instant verificationReviewedAt,
            String testStatus,
            BigDecimal rating,
            BigDecimal hourlyRate,
            BigDecimal recommendedHourlyRate,
            BigDecimal walletBalance,
            List<String> languages,
            List<ExpertiseDto> expertise,
            int totalSessions,
            String onboardingStatus,
            String teachingMode,
            List<String> modalities,
            Integer teachingExperienceYears,
            String city,
            String gender,
            MarketplaceStatsDto marketplace,
            FinancialSummaryDto financials,
            CalendarConnectionSummaryDto calendar,
            Object assessmentIntegrity
    ) {
    }

    public record ExpertiseDto(String category, String subcategory) {
    }

    public record MarketplaceStatsDto(
            long totalBookings,
            long completedBookings,
            long cancelledBookings,
            long noShows
    ) {
    }

    public record FinancialSummaryDto(
            BigDecimal gmv,
            BigDecimal platformRevenue,
            BigDecimal mentorPayouts
    ) {
    }

    public record CalendarConnectionSummaryDto(
            boolean connected,
            String status,
            String googleEmail,
            String lastError
    ) {
    }

    public record ReasonRequest(String reason) {
    }

    public record MenteeListItemDto(
            UUID id,
            String firstName,
            String lastName,
            String email,
            String phoneNumber,
            String phoneCountryCode,
            String accountStatus,
            Instant createdAt
    ) {
    }

    public record InterestSummaryDto(
            String categoryId,
            String subcategoryId,
            String language
    ) {
    }

    public record MenteeDetailDto(
            PersonSummaryDto user,
            Integer age,
            String preferredLearningMode,
            String preferredSchedule,
            List<InterestSummaryDto> interests,
            String guardianName,
            String guardianPhone,
            long totalBookings,
            long completedBookings,
            BigDecimal totalPaid,
            Instant createdAt
    ) {
    }

    public record BookingListItemDto(
            UUID id,
            String status,
            Instant scheduledTime,
            UUID mentorId,
            String mentorName,
            UUID menteeId,
            String menteeName,
            String calendarSyncStatus,
            BigDecimal totalAmount,
            String paymentStatus
    ) {
    }

    public record BookingDetailDto(
            UUID id,
            String status,
            String type,
            String sessionMode,
            Instant scheduledTime,
            Instant startTime,
            Instant endTime,
            BigDecimal totalAmount,
            String notes,
            String cancellationReason,
            Instant cancelledAt,
            String meetingProvider,
            String meetingUrl,
            String calendarSyncStatus,
            String calendarSyncError,
            Instant calendarSyncedAt,
            String googleCalendarEventId,
            String googleMeetConferenceId,
            PersonSummaryDto mentee,
            MentorBriefDto mentor,
            List<PaymentBriefDto> payments,
            List<ReportBriefDto> reports
    ) {
    }

    public record MentorBriefDto(UUID id, String firstName, String lastName, String email) {
    }

    public record PaymentBriefDto(
            UUID id,
            BigDecimal amount,
            BigDecimal platformFeeAmount,
            BigDecimal mentorAmount,
            String status,
            String currency,
            String paymentReference,
            String paymentSessionIdMasked,
            Instant confirmedAt,
            Instant createdAt
    ) {
    }

    public record ReportBriefDto(
            UUID id,
            String category,
            String status,
            String priority,
            Instant createdAt
    ) {
    }

    public record FinanceSummaryDto(
            RangeDto range,
            BigDecimal gmv,
            BigDecimal platformRevenue,
            BigDecimal mentorPayouts,
            BigDecimal paymentGatewayFees,
            boolean paymentGatewayFeesAvailable,
            BigDecimal refunds,
            BigDecimal netContribution,
            boolean netContributionAvailable,
            String currency
    ) {
    }

    public record TransactionListItemDto(
            UUID id,
            String paymentReference,
            String status,
            BigDecimal amount,
            BigDecimal platformFeeAmount,
            BigDecimal mentorAmount,
            BigDecimal gatewayFee,
            boolean gatewayFeeAvailable,
            BigDecimal refundTotal,
            String currency,
            UUID bookingId,
            UUID packagePurchaseId,
            String learnerName,
            String mentorName,
            Instant confirmedAt,
            Instant createdAt
    ) {
    }

    public record VerificationQueuesDto(
            List<MentorListItemDto> pending,
            List<MentorListItemDto> approved,
            List<MentorListItemDto> rejected,
            List<MentorListItemDto> needsMoreInfo
    ) {
    }

    public record RequestInfoRequest(String note) {
    }

    public record AssessmentAttemptAdminDto(
            UUID id,
            UUID mentorId,
            String mentorName,
            String assessmentType,
            int attemptNumber,
            String status,
            String integrityReviewFlag,
            Integer attentionWarningCount,
            Integer faceNotDetectedCount,
            Integer headTurnCount,
            Integer visibilityChangeCount,
            Integer fullscreenExitCount,
            BigDecimal score,
            Instant startedAt,
            Instant submittedAt
    ) {
    }

    public record SessionReportListItemDto(
            UUID id,
            UUID bookingId,
            String category,
            String status,
            String priority,
            UUID assignedAdminId,
            String assignedAdminUsername,
            String reporterName,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record SessionReportDetailDto(
            UUID id,
            UUID bookingId,
            String category,
            String details,
            String status,
            String priority,
            UUID assignedAdminId,
            String assignedAdminUsername,
            String internalNotes,
            String resolutionNotes,
            Instant resolvedAt,
            PersonSummaryDto reporter,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record PatchSessionReportRequest(
            String status,
            String priority,
            UUID assignedAdminId,
            String assignedAdminUsername,
            String internalNotes,
            String resolutionNotes,
            Boolean resolve
    ) {
    }

    public record PackageTypeSummaryDto(
            String packageType,
            long unitsSold,
            BigDecimal gmv,
            BigDecimal revenue,
            Double completionPercent,
            Double expiryPercent,
            Double refundPercent
    ) {
    }

    public record PackagesSummaryResponse(List<PackageTypeSummaryDto> byType) {
    }

    public record PackagePurchaseListItemDto(
            UUID id,
            String packageType,
            String status,
            BigDecimal learnerPaidAmount,
            BigDecimal platformCommissionAmount,
            BigDecimal mentorPayoutAmount,
            int purchasedClassCount,
            int remainingClassCount,
            String mentorName,
            String menteeName,
            Instant purchasedAt,
            Instant expiresAt
    ) {
    }

    public record CategoryAggregateDto(
            String category,
            long mentorCount,
            long bookingCount,
            BigDecimal revenue
    ) {
    }

    public record CalendarOpsResponse(
            List<CalendarReauthItemDto> requiresReauth,
            List<CalendarSyncFailureDto> syncFailures,
            List<BookingWithoutMeetDto> sessionsWithoutMeet
    ) {
    }

    public record CalendarReauthItemDto(
            UUID connectionId,
            UUID mentorId,
            String mentorName,
            String googleEmail,
            String lastError,
            Instant updatedAt
    ) {
    }

    public record CalendarSyncFailureDto(
            UUID bookingId,
            UUID mentorId,
            String mentorName,
            String error,
            Instant scheduledTime
    ) {
    }

    public record BookingWithoutMeetDto(
            UUID bookingId,
            UUID mentorId,
            String mentorName,
            String status,
            Instant scheduledTime
    ) {
    }

    public record NotificationItemDto(
            String id,
            String severity,
            String message,
            long count,
            String href,
            boolean read,
            String note
    ) {
    }

    public record AuditLogItemDto(
            UUID id,
            Instant createdAt,
            UUID adminId,
            String adminUsername,
            String action,
            String targetType,
            String targetId,
            String oldValue,
            String newValue,
            String reason,
            String sourceIp
    ) {
    }

    public record GlobalSearchResponse(
            List<MentorListItemDto> mentors,
            List<MenteeListItemDto> mentees,
            List<BookingListItemDto> bookings,
            List<TransactionListItemDto> payments,
            List<SessionReportListItemDto> reports
    ) {
    }

    public record AdminSettingsDto(
            UUID adminId,
            String username,
            String kind,
            BigDecimal platformFeePercent,
            String currency
    ) {
    }
}
