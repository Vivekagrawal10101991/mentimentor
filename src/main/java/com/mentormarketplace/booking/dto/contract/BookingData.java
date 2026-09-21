package com.mentormarketplace.booking.dto.contract;

import java.time.Instant;
import java.util.UUID;

public record BookingData(
        UUID bookingId,
        UUID menteeId,
        UUID mentorId,
        UUID packageId,
        UUID purchasedLearningPackageId,
        String bookingType,
        String sessionMode,
        String status,
        Instant startTime,
        Instant endTime,
        Instant scheduledStartTime,
        PricingBreakdownData pricing,
        Instant sessionStartOtpIssuedAt,
        Instant sessionStartOtpExpiresAt,
        Instant createdAt,
        Instant updatedAt,
        String meetingProvider,
        String meetingUrl,
        boolean hasMeetingLink,
        Instant mentorJoinedAt,
        Instant menteeJoinedAt,
        String mentorDisplayName,
        String menteeDisplayName,
        String topic,
        String viewerRole,
        SessionJoinWindowData joinWindow,
        boolean canJoinClass,
        String joinBlockedReason,
        boolean canManageMeetingLink,
        boolean canMarkComplete,
        String recordingsNote,
        String calendarSyncStatus,
        String calendarSyncError,
        boolean calendarSynced,
        boolean meetReady,
        String googleCalendarHtmlLink,
        boolean canViewGoogleCalendar,
        boolean canRetryCalendarSync,
        boolean classFullyReady
) {
}
