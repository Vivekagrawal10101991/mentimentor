package com.mentormarketplace.booking.service;

import com.mentormarketplace.booking.dto.contract.BookingData;
import com.mentormarketplace.booking.dto.contract.BookingEnvelope;
import com.mentormarketplace.booking.dto.contract.PricingBreakdownData;
import com.mentormarketplace.booking.dto.contract.SessionJoinWindowData;
import com.mentormarketplace.booking.meeting.SessionJoinWindowCalculator;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.BookingType;
import com.mentormarketplace.booking.model.MeetingProvider;
import com.mentormarketplace.calendar.model.CalendarSyncStatus;
import com.mentormarketplace.user.model.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class BookingContractMapper {

    public static final String RECORDINGS_NOTE =
            "Classes are not recorded or stored by MentiMentor.";

    private BookingContractMapper() {
    }

    public static BookingEnvelope toEnvelope(
            Booking b,
            UUID viewerUserId,
            SessionJoinWindowCalculator.JoinWindow window
    ) {
        return new BookingEnvelope(toData(b, viewerUserId, window));
    }

    /** Backward-compatible envelope without join-window enrichment (tests / internal). */
    public static BookingEnvelope toEnvelope(Booking b) {
        return new BookingEnvelope(toData(b, null, null));
    }

    public static BookingData toData(
            Booking b,
            UUID viewerUserId,
            SessionJoinWindowCalculator.JoinWindow window
    ) {
        Instant start = b.getStartTime() != null
                ? b.getStartTime()
                : (b.getScheduledTime() != null ? b.getScheduledTime() : b.getCreatedAt());
        Instant end = b.getEndTime() != null
                ? b.getEndTime()
                : (window != null ? window.scheduledEnd() : start.plusSeconds(3600));

        int payable = estimatePayablePaise(b);
        PricingBreakdownData pricing = new PricingBreakdownData(payable, 0, payable, "INR");

        String sessionMode = b.getSessionMode() != null ? b.getSessionMode().name().toLowerCase() : "video";
        String meetingProvider = b.getMeetingProvider() != null
                ? b.getMeetingProvider().name()
                : (b.hasMeetingLink() ? MeetingProvider.GOOGLE_MEET.name() : null);

        String viewerRole = resolveViewerRole(b, viewerUserId);
        boolean hasLink = b.hasMeetingLink();
        boolean statusAllowsJoin = b.getStatus() == BookingStatus.confirmed
                || b.getStatus() == BookingStatus.started;
        boolean canJoinByTime = window == null || window.canJoinByTime();
        boolean canJoinClass = statusAllowsJoin && hasLink && canJoinByTime;

        String joinBlockedReason = null;
        if (b.getStatus() == BookingStatus.cancelled) {
            joinBlockedReason = "cancelled";
        } else if (!statusAllowsJoin) {
            joinBlockedReason = "status";
        } else if (!hasLink) {
            joinBlockedReason = "missing_link";
        } else if (!canJoinByTime && window != null) {
            joinBlockedReason = window.reason();
        }

        boolean isMentor = "mentor".equals(viewerRole);
        // Manual Meet paste removed from product UX; keep false for API clients.
        boolean canManageMeetingLink = false;
        boolean canMarkComplete = (isMentor || "mentee".equals(viewerRole))
                && (b.getStatus() == BookingStatus.started
                || (b.getStatus() == BookingStatus.confirmed && hasLink));

        SessionJoinWindowData joinWindowData = window == null ? null : new SessionJoinWindowData(
                window.serverNow(),
                window.scheduledStart(),
                window.scheduledEnd(),
                window.opensAt(),
                window.closesAt(),
                window.durationMinutes(),
                window.canJoinByTime(),
                window.reason()
        );

        User mentorUser = b.getMentor().getUser();
        User mentee = b.getMentee();

        CalendarSyncStatus syncStatus = b.getCalendarSyncStatus() != null
                ? b.getCalendarSyncStatus()
                : CalendarSyncStatus.NONE;
        boolean calendarSynced = syncStatus == CalendarSyncStatus.SYNCED
                || (hasLink && b.getGoogleCalendarEventId() != null);
        boolean meetReady = hasLink;
        boolean classFullyReady = calendarSynced && meetReady
                && (b.getStatus() == BookingStatus.confirmed || b.getStatus() == BookingStatus.started);
        boolean canRetryCalendarSync = isMentor
                && (syncStatus == CalendarSyncStatus.FAILED
                || syncStatus == CalendarSyncStatus.PENDING
                || syncStatus == CalendarSyncStatus.REQUIRES_REAUTH);
        boolean canViewGoogleCalendar = isMentor
                && b.getGoogleCalendarHtmlLink() != null
                && !b.getGoogleCalendarHtmlLink().isBlank();

        return new BookingData(
                b.getId(),
                mentee.getId(),
                b.getMentor().getId(),
                b.getPackageId(),
                b.getPurchasedLearningPackageId(),
                b.getType() == BookingType.INSTANT ? "instant" : "scheduled",
                sessionMode,
                toApiStatus(b.getStatus()),
                start,
                end,
                b.getScheduledTime(),
                pricing,
                b.getSessionStartOtpIssuedAt(),
                b.getSessionStartOtpExpiresAt(),
                b.getCreatedAt(),
                b.getUpdatedAt(),
                meetingProvider,
                // Never expose raw Meet URL on booking GET — join endpoint returns it when allowed.
                null,
                hasLink,
                b.getMentorJoinedAt(),
                b.getMenteeJoinedAt(),
                displayName(mentorUser),
                displayName(mentee),
                blankToNull(b.getNotes()),
                viewerRole,
                joinWindowData,
                canJoinClass,
                joinBlockedReason,
                canManageMeetingLink,
                canMarkComplete,
                RECORDINGS_NOTE,
                syncStatus.name(),
                syncStatus == CalendarSyncStatus.FAILED || syncStatus == CalendarSyncStatus.REQUIRES_REAUTH
                        ? b.getCalendarSyncError()
                        : null,
                calendarSynced,
                meetReady,
                canViewGoogleCalendar ? b.getGoogleCalendarHtmlLink() : null,
                canViewGoogleCalendar,
                canRetryCalendarSync,
                classFullyReady
        );
    }

    public static String toApiStatus(BookingStatus status) {
        return status.name();
    }

    public static int estimatePayablePaise(Booking b) {
        if (b.isPackageRedemption()) {
            return 0;
        }
        BigDecimal hourly = b.getMentor().getHourlyRate();
        if (hourly == null) {
            return 0;
        }
        BigDecimal rupees = hourly.setScale(2, RoundingMode.HALF_UP);
        return rupees.multiply(BigDecimal.valueOf(100)).intValue();
    }

    public static String resolveViewerRole(Booking b, UUID viewerUserId) {
        if (viewerUserId == null) {
            return null;
        }
        if (Objects.equals(b.getMentor().getUser().getId(), viewerUserId)) {
            return "mentor";
        }
        if (Objects.equals(b.getMentee().getId(), viewerUserId)) {
            return "mentee";
        }
        return null;
    }

    public static String displayName(User user) {
        if (user == null) {
            return "Participant";
        }
        String first = blankToNull(user.getFirstName());
        String last = blankToNull(user.getLastName());
        if (first != null && last != null) {
            return first + " " + last;
        }
        if (first != null) {
            return first;
        }
        if (last != null) {
            return last;
        }
        return "Participant";
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
