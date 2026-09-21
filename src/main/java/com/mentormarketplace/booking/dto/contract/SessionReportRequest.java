package com.mentormarketplace.booking.dto.contract;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionReportRequest(
        @NotBlank String category,
        @Size(max = 1000) String details
) {
}
