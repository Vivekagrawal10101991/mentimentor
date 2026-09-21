package com.mentormarketplace.booking.meeting;

import com.mentormarketplace.booking.model.MeetingProvider;

/**
 * Abstraction for attaching a live meeting to a booking.
 * MVP uses {@link GoogleMeetManualProvider}; a future Google Calendar/Meet API
 * provider can implement the same contract.
 */
public interface MeetingProviderService {

    MeetingProvider provider();

    /**
     * Validates and normalizes a mentor-supplied meeting URL.
     *
     * @throws com.mentormarketplace.common.exception.BadRequestException if invalid
     */
    String normalizeAndValidateMeetingUrl(String rawUrl);
}
