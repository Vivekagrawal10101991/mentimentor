package com.mentormarketplace.notification;

/**
 * Central transactional notification event catalogue. Extensible — add values without
 * creating separate code paths per email type.
 */
public enum NotificationEventType {
    // Account
    ACCOUNT_CREATED,

    // Mentor
    MENTOR_APPLICATION_SUBMITTED,
    MENTOR_APPROVED,
    MENTOR_REJECTED,
    MENTOR_INFO_REQUIRED,

    // Booking
    BOOKING_REQUESTED,
    BOOKING_CONFIRMED,
    BOOKING_CANCELLED,
    BOOKING_RESCHEDULED,
    BOOKING_FAILED,

    // Session
    SESSION_REMINDER_24H,
    SESSION_REMINDER_10M,
    SESSION_STARTED,
    SESSION_COMPLETED,
    SESSION_NO_SHOW,
    SESSION_REPORT_CREATED,
    SESSION_REPORT_UPDATED,

    // Payments / packages
    PAYMENT_SUCCESSFUL,
    PAYMENT_FAILED,
    PACKAGE_PURCHASED,
    PACKAGE_LOW_BALANCE,
    PACKAGE_EXPIRING,
    PACKAGE_EXPIRED,
    REFUND_ISSUED,

    // Calendar
    GOOGLE_CALENDAR_CONNECTED,
    GOOGLE_CALENDAR_DISCONNECTED,
    GOOGLE_CALENDAR_REAUTH_REQUIRED,
    GOOGLE_CALENDAR_SYNC_FAILED,

    // Learner / marketplace
    LEARNING_REQUEST_CREATED,
    /** Ops/admin alert when a mentee submits a learning request. */
    LEARNING_REQUEST_CREATED_ADMIN,
    MENTOR_MATCH_FOUND,
    MENTOR_AVAILABILITY_MATCHED
}
