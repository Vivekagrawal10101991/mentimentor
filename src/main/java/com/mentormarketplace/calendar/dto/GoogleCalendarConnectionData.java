package com.mentormarketplace.calendar.dto;

import java.time.Instant;

public record GoogleCalendarConnectionData(
        String status,
        String googleEmail,
        String selectedCalendarId,
        String scopesGranted,
        Instant connectedAt,
        String lastError,
        boolean connected,
        boolean requiresReauth
) {
}
