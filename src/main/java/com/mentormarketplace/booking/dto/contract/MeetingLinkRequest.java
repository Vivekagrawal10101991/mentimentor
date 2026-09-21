package com.mentormarketplace.booking.dto.contract;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MeetingLinkRequest(
        @NotBlank @Size(max = 512) String meetingUrl
) {
}
