package com.mentormarketplace.calendar.client;

import java.time.Instant;
import java.util.List;

/**
 * Narrow Google Calendar / OAuth HTTP surface used by MentiMentor.
 * Implementations must never log tokens or authorization codes.
 */
public interface GoogleCalendarClient {

    TokenResponse exchangeAuthorizationCode(String code, String redirectUri);

    TokenResponse refreshAccessToken(String refreshToken);

    TokenUserInfo fetchUserInfo(String accessToken);

    FreeBusyResponse queryFreeBusy(String accessToken, String calendarId, Instant timeMin, Instant timeMax);

    CalendarEventResponse insertEvent(
            String accessToken,
            String calendarId,
            CalendarEventRequest request,
            boolean createConference
    );

    CalendarEventResponse updateEvent(
            String accessToken,
            String calendarId,
            String eventId,
            CalendarEventRequest request,
            boolean preserveConference
    );

    CalendarEventResponse getEvent(String accessToken, String calendarId, String eventId);

    void cancelEvent(String accessToken, String calendarId, String eventId);

    record TokenResponse(
            String accessToken,
            String refreshToken,
            Instant expiresAt,
            String scope,
            String idToken
    ) {
    }

    record TokenUserInfo(String subject, String email) {
    }

    record FreeBusyResponse(List<BusyPeriod> busyPeriods) {
    }

    record BusyPeriod(Instant start, Instant end) {
    }

    record CalendarEventRequest(
            String summary,
            String description,
            Instant start,
            Instant end,
            String timeZone,
            String mentorEmail,
            String menteeEmail,
            String meetRequestId
    ) {
    }

    record CalendarEventResponse(
            String eventId,
            String htmlLink,
            String hangoutLink,
            String conferenceId,
            String conferenceStatus,
            String meetJoinUrl
    ) {
        public boolean isConferencePending() {
            return conferenceStatus != null
                    && conferenceStatus.equalsIgnoreCase("pending");
        }

        public boolean hasMeetJoinUrl() {
            return meetJoinUrl != null && !meetJoinUrl.isBlank();
        }
    }
}
