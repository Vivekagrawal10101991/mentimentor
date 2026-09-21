package com.mentormarketplace.booking.dto.contract;

import java.util.UUID;

public record SessionReportData(
        UUID reportId,
        UUID bookingId,
        String category,
        String status
) {
}
