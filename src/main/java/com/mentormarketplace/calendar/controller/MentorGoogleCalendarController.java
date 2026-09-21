package com.mentormarketplace.calendar.controller;

import com.mentormarketplace.calendar.dto.GoogleCalendarConnectUrlData;
import com.mentormarketplace.calendar.dto.GoogleCalendarConnectionData;
import com.mentormarketplace.calendar.service.GoogleCalendarConnectionService;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/mentors/me/google-calendar")
public class MentorGoogleCalendarController {

    private final GoogleCalendarConnectionService connectionService;

    public MentorGoogleCalendarController(GoogleCalendarConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    @GetMapping
    public ResponseEntity<Map<String, GoogleCalendarConnectionData>> status() {
        return ResponseEntity.ok(Map.of("data", connectionService.getConnectionStatus(currentUserId())));
    }

    @PostMapping("/connect")
    public ResponseEntity<Map<String, GoogleCalendarConnectUrlData>> connect() {
        return ResponseEntity.ok(Map.of("data", connectionService.beginConnect(currentUserId())));
    }

    @DeleteMapping
    public ResponseEntity<Map<String, GoogleCalendarConnectionData>> disconnect() {
        return ResponseEntity.ok(Map.of("data", connectionService.disconnect(currentUserId())));
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UUID id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return id;
    }
}
