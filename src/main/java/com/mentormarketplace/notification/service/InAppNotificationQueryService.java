package com.mentormarketplace.notification.service;

import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.notification.dto.InAppNotificationDto;
import com.mentormarketplace.notification.dto.NotificationListResponse;
import com.mentormarketplace.notification.dto.UnreadCountResponse;
import com.mentormarketplace.notification.model.InAppNotification;
import com.mentormarketplace.notification.repository.InAppNotificationRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InAppNotificationQueryService {

    private final InAppNotificationRepository repository;

    public InAppNotificationQueryService(InAppNotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public NotificationListResponse list(UUID userId, int page, int pageSize) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        List<InAppNotificationDto> data = repository
                .findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(safePage, safeSize))
                .stream()
                .map(this::toDto)
                .toList();
        long unread = repository.countByUserIdAndReadAtIsNull(userId);
        return new NotificationListResponse(data, unread);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(UUID userId) {
        return new UnreadCountResponse(repository.countByUserIdAndReadAtIsNull(userId));
    }

    @Transactional
    public InAppNotificationDto markRead(UUID userId, UUID notificationId) {
        InAppNotification n = repository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
            repository.save(n);
        }
        return toDto(n);
    }

    @Transactional
    public UnreadCountResponse markAllRead(UUID userId) {
        repository.markAllRead(userId);
        return unreadCount(userId);
    }

    private InAppNotificationDto toDto(InAppNotification n) {
        return new InAppNotificationDto(
                n.getId(),
                n.getEventType().name(),
                n.getTitle(),
                n.getMessage(),
                n.getRelatedEntityType().name(),
                n.getRelatedEntityId(),
                n.getActionPath(),
                n.isUnread(),
                n.getCreatedAt(),
                n.getReadAt()
        );
    }
}
