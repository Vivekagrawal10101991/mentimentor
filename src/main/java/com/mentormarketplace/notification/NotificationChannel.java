package com.mentormarketplace.notification;

/**
 * Notification delivery channels. Only EMAIL, IN_APP, and CALENDAR are active for MVP.
 * SMS / WHATSAPP / PUSH reserved for future use.
 */
public enum NotificationChannel {
    EMAIL,
    IN_APP,
    CALENDAR,
    SMS,
    WHATSAPP,
    PUSH
}
