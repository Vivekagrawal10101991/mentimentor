package com.mentormarketplace.notification.controller;

import com.mentormarketplace.notification.dto.InAppNotificationDto;
import com.mentormarketplace.notification.dto.NotificationListResponse;
import com.mentormarketplace.notification.dto.UnreadCountResponse;
import com.mentormarketplace.notification.service.InAppNotificationQueryService;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final InAppNotificationQueryService queryService;

    public NotificationController(InAppNotificationQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public ResponseEntity<NotificationListResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int pageSize
    ) {
        return ResponseEntity.ok(queryService.list(currentUserId(), page, pageSize));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> unreadCount() {
        return ResponseEntity.ok(queryService.unreadCount(currentUserId()));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<InAppNotificationDto> markRead(@PathVariable UUID id) {
        return ResponseEntity.ok(queryService.markRead(currentUserId(), id));
    }

    @PostMapping("/read-all")
    public ResponseEntity<UnreadCountResponse> markAllRead() {
        return ResponseEntity.ok(queryService.markAllRead(currentUserId()));
    }

    private UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return UUID.fromString(auth.getPrincipal().toString());
    }
}
