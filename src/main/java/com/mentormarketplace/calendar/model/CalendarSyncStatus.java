package com.mentormarketplace.calendar.model;

public enum CalendarSyncStatus {
    /** No Calendar sync attempted yet (or not applicable). */
    NONE,
    /** Event create/update in progress or Meet conference still pending. */
    PENDING,
    /** Calendar event and Meet join URL are ready. */
    SYNCED,
    /** Sync failed; booking remains source of truth. Safe to retry. */
    FAILED,
    /** Mentor must reconnect Google Calendar before sync can succeed. */
    REQUIRES_REAUTH
}
