package com.mentormarketplace.calendar.service;

import com.mentormarketplace.calendar.client.GoogleAuthRevokedException;
import com.mentormarketplace.calendar.client.GoogleCalendarClient;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.TokenResponse;
import com.mentormarketplace.calendar.crypto.TokenEncryptionService;
import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Obtains usable access tokens for a mentor's Google Calendar connection.
 * Never logs token values.
 */
@Service
public class GoogleCalendarTokenService {

    private static final Logger log = LoggerFactory.getLogger(GoogleCalendarTokenService.class);

    private final MentorGoogleCalendarConnectionRepository connectionRepository;
    private final TokenEncryptionService tokenEncryptionService;
    private final GoogleCalendarClient googleCalendarClient;

    public GoogleCalendarTokenService(
            MentorGoogleCalendarConnectionRepository connectionRepository,
            TokenEncryptionService tokenEncryptionService,
            GoogleCalendarClient googleCalendarClient
    ) {
        this.connectionRepository = connectionRepository;
        this.tokenEncryptionService = tokenEncryptionService;
        this.googleCalendarClient = googleCalendarClient;
    }

    @Transactional
    public AccessContext requireAccess(MentorGoogleCalendarConnection connection) {
        if (connection == null || !connection.isUsable()) {
            throw new BadRequestException("Google Calendar is not connected");
        }
        try {
            String refreshToken = tokenEncryptionService.decrypt(connection.getEncryptedRefreshToken());
            TokenResponse tokens = googleCalendarClient.refreshAccessToken(refreshToken);
            connection.setAccessTokenExpiresAt(tokens.expiresAt());
            connection.setLastError(null);
            connectionRepository.save(connection);
            return new AccessContext(connection, tokens.accessToken());
        } catch (GoogleAuthRevokedException e) {
            markRequiresReauth(connection, e.getMessage());
            throw e;
        }
    }

    @Transactional
    public void markRequiresReauth(MentorGoogleCalendarConnection connection, String message) {
        connection.setStatus(GoogleCalendarConnectionStatus.REQUIRES_REAUTH);
        connection.setLastError(truncate(message));
        connectionRepository.save(connection);
        log.warn(
                "Google Calendar connection {} for mentor {} requires reauth",
                connection.getId(),
                connection.getMentor() != null ? connection.getMentor().getId() : null
        );
    }

    public MentorGoogleCalendarConnection requireConnectionForMentor(java.util.UUID mentorId) {
        return connectionRepository.findByMentor_Id(mentorId)
                .filter(MentorGoogleCalendarConnection::isUsable)
                .orElseThrow(() -> new BadRequestException(
                        "Mentor must connect Google Calendar before scheduling classes"));
    }

    public MentorGoogleCalendarConnection findConnectionOrThrow(java.util.UUID mentorId) {
        return connectionRepository.findByMentor_Id(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Google Calendar connection not found"));
    }

    private static String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= 512 ? message : message.substring(0, 512);
    }

    public record AccessContext(MentorGoogleCalendarConnection connection, String accessToken) {
    }
}
