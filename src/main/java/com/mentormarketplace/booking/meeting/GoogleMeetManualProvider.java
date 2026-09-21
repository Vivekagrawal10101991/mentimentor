package com.mentormarketplace.booking.meeting;

import com.mentormarketplace.booking.model.MeetingProvider;
import com.mentormarketplace.common.exception.BadRequestException;
import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.stereotype.Component;

/**
 * MVP meeting provider: stores a mentor-provided Google Meet URL.
 * Does not call Google Calendar/Meet APIs.
 */
@Component
public class GoogleMeetManualProvider implements MeetingProviderService {

    private static final int MAX_URL_LENGTH = 512;

    @Override
    public MeetingProvider provider() {
        return MeetingProvider.GOOGLE_MEET;
    }

    @Override
    public String normalizeAndValidateMeetingUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BadRequestException("meetingUrl is required");
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > MAX_URL_LENGTH) {
            throw new BadRequestException("meetingUrl is too long");
        }

        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw new BadRequestException("meetingUrl must be a valid URL");
        }

        String scheme = uri.getScheme();
        if (scheme == null || !"https".equalsIgnoreCase(scheme)) {
            throw new BadRequestException("meetingUrl must use https");
        }

        String host = uri.getHost();
        if (host == null) {
            throw new BadRequestException("meetingUrl must include a host");
        }
        String normalizedHost = host.toLowerCase();
        if (!"meet.google.com".equals(normalizedHost)) {
            throw new BadRequestException("meetingUrl must be a meet.google.com link");
        }

        String path = uri.getPath();
        if (path == null || path.isBlank() || "/".equals(path)) {
            throw new BadRequestException("meetingUrl must include a Meet room path");
        }

        // Drop fragments; keep query if present (Meet rarely needs it).
        StringBuilder normalized = new StringBuilder("https://meet.google.com");
        normalized.append(path);
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            normalized.append('?').append(uri.getRawQuery());
        }
        return normalized.toString();
    }
}
