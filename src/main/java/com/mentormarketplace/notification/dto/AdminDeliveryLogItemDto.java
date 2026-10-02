package com.mentormarketplace.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record AdminDeliveryLogItemDto(
        UUID id,
        String eventType,
        UUID userId,
        String channel,
        String status,
        String recipientAddress,
        String subject,
        String relatedEntityType,
        UUID relatedEntityId,
        String failureReason,
        int retryCount,
        Instant createdAt,
        Instant sentAt
) {
}
