package com.mentormarketplace.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mentormarketplace.auth.service.SessionRefreshService;
import com.mentormarketplace.common.exception.UnauthorizedCredentialsException;
import com.mentormarketplace.config.JwtProperties;
import com.mentormarketplace.parentaccess.ParentAccessService;
import com.mentormarketplace.user.model.AccountStatus;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionRefreshServiceTest {

    private final UUID userId = UUID.randomUUID();
    private final User user = mock(User.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ParentAccessService parents = mock(ParentAccessService.class);
    private final JwtTokenService tokens = tokens("secret", Duration.ofDays(7));

    @BeforeEach
    void setUp() {
        when(user.getId()).thenReturn(userId);
        when(user.getRoles()).thenReturn(List.of("mentee", "mentor"));
        when(user.getAccountStatus()).thenReturn(AccountStatus.ACTIVE);
        when(users.findById(userId)).thenReturn(Optional.of(user));
    }

    @Test
    void givesANewAccessTokenWithCurrentRoles() {
        String refreshToken = tokens.createRefreshToken(userId);
        var session = service().refresh(refreshToken);
        var claims = tokens.parseAndValidate(session.accessToken());
        assertEquals(userId.toString(), claims.getSubject());
        assertEquals(List.of("mentee", "mentor"), claims.get("roles", List.class));
        assertFalse(JwtTokenService.isRefreshToken(claims));
        assertEquals(refreshToken, session.refreshToken());
    }

    @Test
    void refusesAnythingButAValidRefreshToken() {
        assertRefused("nonsense");
        assertRefused(tokens.createAccessToken(userId, List.of("mentee")));
        assertRefused(tokens("secret", Duration.ofMinutes(-1)).createRefreshToken(userId));
        assertRefused(tokens("other-secret", Duration.ofDays(7)).createRefreshToken(userId));
    }

    @Test
    void refusesSuspendedDeletedAndAdminAccounts() {
        when(user.getAccountStatus()).thenReturn(AccountStatus.SUSPENDED);
        assertRefused(tokens.createRefreshToken(userId));
        when(user.getAccountStatus()).thenReturn(AccountStatus.ACTIVE);
        when(user.getRoles()).thenReturn(List.of("mentee", "admin"));
        assertRefused(tokens.createRefreshToken(userId));
        assertRefused(tokens.createRefreshToken(UUID.randomUUID()));
    }

    private void assertRefused(String token) {
        assertThrows(UnauthorizedCredentialsException.class, () -> service().refresh(token));
    }

    private SessionRefreshService service() {
        return new SessionRefreshService(tokens, properties("secret", Duration.ofDays(7)), users, parents);
    }

    private static JwtTokenService tokens(String secret, Duration refreshTtl) {
        return new JwtTokenService(properties(secret, refreshTtl));
    }

    private static JwtProperties properties(String secret, Duration refreshTtl) {
        return new JwtProperties(secret, "test", Duration.ofMinutes(15), Duration.ofHours(2), refreshTtl);
    }
}
