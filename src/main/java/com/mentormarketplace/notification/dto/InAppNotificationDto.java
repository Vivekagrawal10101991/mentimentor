package com.mentormarketplace.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record InAppNotificationDto(
        UUID id,
        String eventType,
        String title,
        String message,
        String relatedEntityType,
        UUID relatedEntityId,
        String actionPath,
        boolean unread,
        Instant createdAt,
        Instant readAt
) {
}
