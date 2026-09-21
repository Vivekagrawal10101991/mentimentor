package com.mentormarketplace.calendar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.calendar.client.GoogleAuthRevokedException;
import com.mentormarketplace.calendar.client.GoogleCalendarClient;
import com.mentormarketplace.calendar.client.GoogleCalendarClient.TokenResponse;
import com.mentormarketplace.calendar.crypto.TokenEncryptionService;
import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.config.GoogleOAuthProperties;
import com.mentormarketplace.mentor.model.Mentor;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarTokenServiceTest {

    @Mock MentorGoogleCalendarConnectionRepository connectionRepository;
    @Mock GoogleCalendarClient googleCalendarClient;

    TokenEncryptionService tokenEncryptionService;
    GoogleCalendarTokenService service;
    MentorGoogleCalendarConnection connection;
    String encryptedRefresh;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        for (int i = 0; i < 32; i++) {
            key[i] = (byte) (i + 3);
        }
        tokenEncryptionService = new TokenEncryptionService(
                new GoogleOAuthProperties("c", "s", "http://cb", Base64.getEncoder().encodeToString(key), "http://fe")
        );
        encryptedRefresh = tokenEncryptionService.encrypt("refresh-secret");
        service = new GoogleCalendarTokenService(
                connectionRepository, tokenEncryptionService, googleCalendarClient);
        Mentor mentor = new Mentor();
        ReflectionTestUtils.setField(mentor, "id", UUID.randomUUID());
        connection = new MentorGoogleCalendarConnection();
        ReflectionTestUtils.setField(connection, "id", UUID.randomUUID());
        connection.setMentor(mentor);
        connection.setEncryptedRefreshToken(encryptedRefresh);
        connection.setStatus(GoogleCalendarConnectionStatus.CONNECTED);
        connection.setGoogleSubject("sub");
        connection.setScopesGranted("s");
        connection.setSelectedCalendarId("primary");
    }

    @Test
    void refreshReturnsAccessTokenWithoutLoggingSecrets() {
        Instant expires = Instant.now().plusSeconds(3500);
        when(googleCalendarClient.refreshAccessToken("refresh-secret"))
                .thenReturn(new TokenResponse("access-token", null, expires, null, null));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GoogleCalendarTokenService.AccessContext ctx = service.requireAccess(connection);
        assertEquals("access-token", ctx.accessToken());
        assertEquals(expires, connection.getAccessTokenExpiresAt());
    }

    @Test
    void revokedRefreshMarksRequiresReauth() {
        when(googleCalendarClient.refreshAccessToken("refresh-secret"))
                .thenThrow(new GoogleAuthRevokedException("invalid_grant"));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(GoogleAuthRevokedException.class, () -> service.requireAccess(connection));
        assertEquals(GoogleCalendarConnectionStatus.REQUIRES_REAUTH, connection.getStatus());
        verify(connectionRepository).save(connection);
    }
}
