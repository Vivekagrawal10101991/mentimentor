package com.mentormarketplace.booking.model;

/**
 * Stored as VARCHAR via JPA {@code EnumType.STRING} (ddl-auto friendly).
 * Values align with legacy PostgreSQL {@code booking_status} labels in {@code Repo_detail.sql}.
 */
public enum BookingStatus {
    created,
    payment_pending,
    confirmed,
    started,
    completed,
    cancelled,
    failed,
    mentor_no_show,
    mentee_no_show
}
