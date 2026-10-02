package com.mentormarketplace.notification;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Central channel matrix — which channels apply to which event.
 * Calendar sync itself remains in GoogleCalendarSyncService; CALENDAR here means
 * "coordinate with / rely on calendar" and may SKIP email reminders when calendar
 * already owns the reminder.
 */
public final class NotificationChannelPolicy {

    private static final Map<NotificationEventType, Set<NotificationChannel>> MATRIX = Map.ofEntries(
            entry(NotificationEventType.ACCOUNT_CREATED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.MENTOR_APPLICATION_SUBMITTED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.MENTOR_APPROVED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.MENTOR_REJECTED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.MENTOR_INFO_REQUIRED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.BOOKING_REQUESTED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.BOOKING_CONFIRMED,
                    NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.CALENDAR),
            entry(NotificationEventType.BOOKING_CANCELLED,
                    NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.CALENDAR),
            entry(NotificationEventType.BOOKING_RESCHEDULED,
                    NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.CALENDAR),
            entry(NotificationEventType.BOOKING_FAILED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.SESSION_REMINDER_24H,
                    NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.CALENDAR),
            entry(NotificationEventType.SESSION_REMINDER_10M,
                    NotificationChannel.IN_APP, NotificationChannel.CALENDAR),
            entry(NotificationEventType.SESSION_STARTED, NotificationChannel.IN_APP),
            entry(NotificationEventType.SESSION_COMPLETED, NotificationChannel.IN_APP),
            entry(NotificationEventType.SESSION_NO_SHOW, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.SESSION_REPORT_CREATED, NotificationChannel.IN_APP),
            entry(NotificationEventType.SESSION_REPORT_UPDATED, NotificationChannel.IN_APP),
            entry(NotificationEventType.PAYMENT_SUCCESSFUL, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.PAYMENT_FAILED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.PACKAGE_PURCHASED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.PACKAGE_LOW_BALANCE, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.PACKAGE_EXPIRING, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.PACKAGE_EXPIRED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.REFUND_ISSUED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.GOOGLE_CALENDAR_CONNECTED, NotificationChannel.IN_APP),
            entry(NotificationEventType.GOOGLE_CALENDAR_DISCONNECTED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.GOOGLE_CALENDAR_REAUTH_REQUIRED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.GOOGLE_CALENDAR_SYNC_FAILED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.LEARNING_REQUEST_CREATED, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN, NotificationChannel.EMAIL),
            entry(NotificationEventType.MENTOR_MATCH_FOUND, NotificationChannel.IN_APP, NotificationChannel.EMAIL),
            entry(NotificationEventType.MENTOR_AVAILABILITY_MATCHED, NotificationChannel.IN_APP)
    );

    private NotificationChannelPolicy() {
    }

    public static Set<NotificationChannel> channelsFor(NotificationEventType type) {
        return MATRIX.getOrDefault(type, EnumSet.of(NotificationChannel.IN_APP));
    }

    public static boolean includes(NotificationEventType type, NotificationChannel channel) {
        return channelsFor(type).contains(channel);
    }

    /**
     * Transactional events that cannot be disabled via user preferences.
     */
    public static boolean isTransactionalRequired(NotificationEventType type) {
        return switch (type) {
            case BOOKING_REQUESTED, BOOKING_CONFIRMED, BOOKING_CANCELLED, BOOKING_RESCHEDULED,
                    BOOKING_FAILED, PAYMENT_SUCCESSFUL, PAYMENT_FAILED, PACKAGE_PURCHASED,
                    REFUND_ISSUED, MENTOR_APPROVED, MENTOR_REJECTED, MENTOR_INFO_REQUIRED,
                    ACCOUNT_CREATED, LEARNING_REQUEST_CREATED, LEARNING_REQUEST_CREATED_ADMIN -> true;
            default -> false;
        };
    }

    private static Map.Entry<NotificationEventType, Set<NotificationChannel>> entry(
            NotificationEventType type,
            NotificationChannel... channels
    ) {
        return Map.entry(type, EnumSet.copyOf(Set.of(channels)));
    }
}
