package com.mentormarketplace.calendar.controller;

import com.mentormarketplace.calendar.service.GoogleCalendarConnectionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Browser redirect target for Google Calendar OAuth (authorization-code flow).
 * Separate from {@code POST /auth/google} Sign-In.
 */
@RestController
@RequestMapping("/auth/google/calendar")
public class GoogleCalendarOAuthCallbackController {

    private final GoogleCalendarConnectionService connectionService;

    public GoogleCalendarOAuthCallbackController(GoogleCalendarConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "error", required = false) String error
    ) {
        String redirect = connectionService.completeCallback(code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, redirect)
                .build();
    }
}
