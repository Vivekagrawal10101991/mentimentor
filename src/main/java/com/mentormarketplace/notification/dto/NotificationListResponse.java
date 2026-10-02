package com.mentormarketplace.notification.dto;

import java.util.List;

public record NotificationListResponse(List<InAppNotificationDto> data, long unreadCount) {
}
