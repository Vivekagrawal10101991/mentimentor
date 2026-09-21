package com.mentormarketplace.calendar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.mentormarketplace.config.GoogleOAuthProperties;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.user.model.User;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarConnectionServiceTest {

    @Mock OAuthStateStore stateStore;
    @Mock MentorRepository mentorRepository;
    @Mock MentorGoogleCalendarConnectionRepository connectionRepository;
    @Mock GoogleCalendarClient googleCalendarClient;

    TokenEncryptionService tokenEncryptionService;
    GoogleCalendarConnectionService service;
    UUID mentorUserId;
    Mentor mentor;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        String encodedKey = Base64.getEncoder().encodeToString(key);
        GoogleOAuthProperties props = new GoogleOAuthProperties(
                "client-id",
                "client-secret",
                "http://localhost:8080/auth/google/calendar/callback",
                encodedKey,
                "http://localhost:5173"
        );
        tokenEncryptionService = new TokenEncryptionService(props);
        service = new GoogleCalendarConnectionService(
                props,
                stateStore,
                mentorRepository,
                connectionRepository,
                tokenEncryptionService,
                googleCalendarClient
        );

        mentorUserId = UUID.randomUUID();
        User user = new User();
        ReflectionTestUtils.setField(user, "id", mentorUserId);
        mentor = new Mentor();
        ReflectionTestUtils.setField(mentor, "id", UUID.randomUUID());
        mentor.setUser(user);
    }

    @Test
    void beginConnectStoresStateAndReturnsAuthUrl() {
        when(mentorRepository.findByUserId(mentorUserId)).thenReturn(Optional.of(mentor));

        GoogleCalendarConnectUrlData data = service.beginConnect(mentorUserId);

        assertTrue(data.authorizationUrl().contains("accounts.google.com"));
        assertTrue(data.authorizationUrl().contains("access_type=offline"));
        assertTrue(data.authorizationUrl().contains("calendar.events"));
        assertTrue(data.authorizationUrl().contains("calendar.freebusy"));
        assertFalse(data.authorizationUrl().contains("calendar.readonly"));
        verify(stateStore).put(eq(data.state()), eq(mentorUserId));
    }

    @Test
    void callbackRejectsInvalidState() {
        when(stateStore.consume("bad")).thenReturn(Optional.empty());
        String redirect = service.completeCallback("code", "bad", null);
        assertTrue(redirect.contains("invalid_state"));
    }

    @Test
    void successfulConnectionStoresEncryptedRefreshToken() {
        when(stateStore.consume("good")).thenReturn(Optional.of(mentorUserId));
        when(mentorRepository.findByUserId(mentorUserId)).thenReturn(Optional.of(mentor));
        when(googleCalendarClient.exchangeAuthorizationCode(eq("auth-code"), any()))
                .thenReturn(new TokenResponse(
                        "access", "refresh-plain", Instant.now().plusSeconds(3600),
                        GoogleCalendarConnectionService.SCOPES, null));
        when(googleCalendarClient.fetchUserInfo("access"))
                .thenReturn(new TokenUserInfo("sub-9", "mentor@gmail.com"));
        when(connectionRepository.findByMentor_Id(mentor.getId())).thenReturn(Optional.empty());
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        String redirect = service.completeCallback("auth-code", "good", null);
        assertTrue(redirect.contains("calendar=connected"));

        ArgumentCaptor<MentorGoogleCalendarConnection> captor =
                ArgumentCaptor.forClass(MentorGoogleCalendarConnection.class);
        verify(connectionRepository).save(captor.capture());
        assertEquals(
                "refresh-plain",
                tokenEncryptionService.decrypt(captor.getValue().getEncryptedRefreshToken())
        );
        assertEquals(MentorGoogleCalendarConnection.PRIMARY_CALENDAR_ID, captor.getValue().getSelectedCalendarId());
        assertEquals(GoogleCalendarConnectionStatus.CONNECTED, captor.getValue().getStatus());
    }

    @Test
    void statusReportsDisconnectedWhenMissing() {
        when(mentorRepository.findByUserId(mentorUserId)).thenReturn(Optional.of(mentor));
        when(connectionRepository.findByMentor_Id(mentor.getId())).thenReturn(Optional.empty());

        GoogleCalendarConnectionData data = service.getConnectionStatus(mentorUserId);
        assertFalse(data.connected());
        assertEquals(GoogleCalendarConnectionStatus.DISCONNECTED.name(), data.status());
    }
}
