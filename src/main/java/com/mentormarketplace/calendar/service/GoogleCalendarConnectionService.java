package com.mentormarketplace.calendar.service;

import com.mentormarketplace.calendar.client.GoogleCalendarClient;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.TokenResponse;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.TokenUserInfo;
import com.mentormarketplace.calendar.crypto.TokenEncryptionService;
import com.mentormarketplace.calendar.dto.GoogleCalendarConnectUrlData;
import com.mentormarketplace.calendar.dto.GoogleCalendarConnectionData;
import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.oauth.OAuthStateStore;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.GoogleOAuthProperties;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class GoogleCalendarConnectionService {

    private static final Logger log = LoggerFactory.getLogger(GoogleCalendarConnectionService.class);

    public static final String SCOPE_EVENTS = "https://www.googleapis.com/auth/calendar.events";
    public static final String SCOPE_FREEBUSY = "https://www.googleapis.com/auth/calendar.freebusy";
    public static final String SCOPES = SCOPE_EVENTS + " " + SCOPE_FREEBUSY;

    private final GoogleOAuthProperties properties;
    private final OAuthStateStore stateStore;
    private final MentorRepository mentorRepository;
    private final MentorGoogleCalendarConnectionRepository connectionRepository;
    private final TokenEncryptionService tokenEncryptionService;
    private final GoogleCalendarClient googleCalendarClient;
    private final SecureRandom secureRandom = new SecureRandom();

    public GoogleCalendarConnectionService(
            GoogleOAuthProperties properties,
            OAuthStateStore stateStore,
            MentorRepository mentorRepository,
            MentorGoogleCalendarConnectionRepository connectionRepository,
            TokenEncryptionService tokenEncryptionService,
            GoogleCalendarClient googleCalendarClient
    ) {
        this.properties = properties;
        this.stateStore = stateStore;
        this.mentorRepository = mentorRepository;
        this.connectionRepository = connectionRepository;
        this.tokenEncryptionService = tokenEncryptionService;
        this.googleCalendarClient = googleCalendarClient;
    }

    @Transactional(readOnly = true)
    public GoogleCalendarConnectionData getConnectionStatus(UUID mentorUserId) {
        Mentor mentor = requireMentor(mentorUserId);
        Optional<MentorGoogleCalendarConnection> existing = connectionRepository.findByMentor_Id(mentor.getId());
        if (existing.isEmpty()
                || existing.get().getStatus() == GoogleCalendarConnectionStatus.DISCONNECTED) {
            return new GoogleCalendarConnectionData(
                    GoogleCalendarConnectionStatus.DISCONNECTED.name(),
                    null,
                    MentorGoogleCalendarConnection.PRIMARY_CALENDAR_ID,
                    null,
                    null,
                    null,
                    false,
                    false
            );
        }
        MentorGoogleCalendarConnection c = existing.get();
        boolean requiresReauth = c.getStatus() == GoogleCalendarConnectionStatus.REQUIRES_REAUTH;
        boolean connected = c.getStatus() == GoogleCalendarConnectionStatus.CONNECTED;
        return new GoogleCalendarConnectionData(
                c.getStatus().name(),
                c.getGoogleEmail(),
                c.getSelectedCalendarId(),
                c.getScopesGranted(),
                c.getConnectedAt(),
                requiresReauth ? safeError(c.getLastError()) : null,
                connected,
                requiresReauth
        );
    }

    @Transactional
    public GoogleCalendarConnectUrlData beginConnect(UUID mentorUserId) {
        requireConfigured();
        requireMentor(mentorUserId);
        String state = generateState();
        stateStore.put(state, mentorUserId);

        String authorizationUrl = UriComponentsBuilder
                .fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                .queryParam("client_id", properties.clientId())
                .queryParam("redirect_uri", properties.oauthRedirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", SCOPES)
                .queryParam("access_type", "offline")
                .queryParam("include_granted_scopes", "true")
                .queryParam("prompt", "consent")
                .queryParam("state", state)
                .encode()
                .build()
                .toUriString();

        return new GoogleCalendarConnectUrlData(authorizationUrl, state);
    }

    /**
     * Completes authorization-code exchange. Returns frontend redirect URL.
     */
    @Transactional
    public String completeCallback(String code, String state, String error) {
        String base = trimTrailingSlash(properties.frontendBaseUrl()) + "/dashboard?mode=teach&calendar=";
        if (error != null && !error.isBlank()) {
            log.warn("Google Calendar OAuth returned error={}", error);
            return base + "error";
        }
        if (code == null || code.isBlank() || state == null || state.isBlank()) {
            return base + "error";
        }

        Optional<UUID> mentorUserId = stateStore.consume(state);
        if (mentorUserId.isEmpty()) {
            log.warn("Google Calendar OAuth state validation failed");
            return base + "invalid_state";
        }

        try {
            requireConfigured();
            Mentor mentor = requireMentor(mentorUserId.get());
            TokenResponse tokens = googleCalendarClient.exchangeAuthorizationCode(
                    code, properties.oauthRedirectUri());
            if (tokens.accessToken() == null || tokens.accessToken().isBlank()) {
                return base + "error";
            }

            TokenUserInfo userInfo = googleCalendarClient.fetchUserInfo(tokens.accessToken());
            MentorGoogleCalendarConnection connection = connectionRepository
                    .findByMentor_Id(mentor.getId())
                    .orElseGet(MentorGoogleCalendarConnection::new);

            if (tokens.refreshToken() == null || tokens.refreshToken().isBlank()) {
                if (connection.getEncryptedRefreshToken() == null
                        || connection.getEncryptedRefreshToken().isBlank()) {
                    log.warn("Google Calendar OAuth completed without refresh_token for mentor {}", mentor.getId());
                    return base + "error";
                }
            } else {
                connection.setEncryptedRefreshToken(tokenEncryptionService.encrypt(tokens.refreshToken()));
            }

            connection.setMentor(mentor);
            connection.setGoogleSubject(userInfo.subject());
            connection.setGoogleEmail(userInfo.email());
            connection.setAccessTokenExpiresAt(tokens.expiresAt());
            connection.setScopesGranted(tokens.scope() != null ? tokens.scope() : SCOPES);
            connection.setSelectedCalendarId(MentorGoogleCalendarConnection.PRIMARY_CALENDAR_ID);
            connection.setStatus(GoogleCalendarConnectionStatus.CONNECTED);
            connection.setLastError(null);
            connection.setConnectedAt(Instant.now());
            connectionRepository.save(connection);

            log.info("Google Calendar connected for mentor {}", mentor.getId());
            return base + "connected";
        } catch (Exception e) {
            log.error(
                    "Google Calendar OAuth callback failed: {}",
                    e.getClass().getSimpleName()
            );
            return base + "error";
        }
    }

    @Transactional
    public GoogleCalendarConnectionData disconnect(UUID mentorUserId) {
        Mentor mentor = requireMentor(mentorUserId);
        MentorGoogleCalendarConnection connection = connectionRepository.findByMentor_Id(mentor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Google Calendar connection not found"));
        connection.setStatus(GoogleCalendarConnectionStatus.DISCONNECTED);
        connection.setEncryptedRefreshToken("");
        connection.setLastError(null);
        connectionRepository.save(connection);
        return getConnectionStatus(mentorUserId);
    }

    private Mentor requireMentor(UUID mentorUserId) {
        return mentorRepository.findByUserId(mentorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor profile not found"));
    }

    private void requireConfigured() {
        if (!properties.isCalendarOAuthConfigured()) {
            throw new BadRequestException(
                    "Google Calendar OAuth is not configured on the server");
        }
    }

    private String generateState() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String trimTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "http://localhost:5173";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String safeError(String error) {
        if (error == null || error.isBlank()) {
            return "Your Google Calendar connection needs to be renewed.";
        }
        // Never return raw Google error payloads that might leak internals.
        return "Your Google Calendar connection needs to be renewed.";
    }

    /** Visible for tests. */
    public static String encodeScopeParam(String scopes) {
        return URLEncoder.encode(scopes, StandardCharsets.UTF_8);
    }
}
