package com.mentormarketplace.auth.service;

import com.mentormarketplace.auth.JwtTokenService;
import com.mentormarketplace.auth.dto.UserSummary;
import com.mentormarketplace.auth.dto.VerifyOtpContractResponse;
import com.mentormarketplace.common.exception.UnauthorizedCredentialsException;
import com.mentormarketplace.config.JwtProperties;
import com.mentormarketplace.parentaccess.ParentAccessService;
import com.mentormarketplace.user.model.AccountStatus;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Keeps students, mentors and parents signed in. Admins sign in again when their short session ends. */
@Service
public class SessionRefreshService {

    private final JwtTokenService jwtTokenService;
    private final JwtProperties jwtProperties;
    private final UserRepository userRepository;
    private final ParentAccessService parentAccessService;

    public SessionRefreshService(
            JwtTokenService jwtTokenService,
            JwtProperties jwtProperties,
            UserRepository userRepository,
            ParentAccessService parentAccessService
    ) {
        this.jwtTokenService = jwtTokenService;
        this.jwtProperties = jwtProperties;
        this.userRepository = userRepository;
        this.parentAccessService = parentAccessService;
    }

    /**
     * Issues a new access token with the user's current roles. The refresh token is returned unchanged,
     * so a session still ends when it expires.
     */
    public VerifyOtpContractResponse refresh(String refreshToken) {
        UUID id = userIdFrom(refreshToken);
        return parentAccessService.refresh(id, refreshToken).orElseGet(() -> refreshUser(id, refreshToken));
    }

    private VerifyOtpContractResponse refreshUser(UUID id, String refreshToken) {
        User user = userRepository.findById(id)
                .filter(u -> u.getAccountStatus() != AccountStatus.SUSPENDED)
                .filter(u -> u.getRoles().stream()
                        .noneMatch(r -> r.equalsIgnoreCase("admin") || r.equalsIgnoreCase("super_admin")))
                .orElseThrow(SessionRefreshService::signInAgain);
        return new VerifyOtpContractResponse(
                jwtTokenService.createAccessToken(user.getId(), user.getRoles()),
                refreshToken,
                "Bearer",
                Math.max(60, jwtProperties.accessTokenTtl().toSeconds()),
                UserSummary.fromUser(user)
        );
    }

    private UUID userIdFrom(String refreshToken) {
        try {
            Claims claims = jwtTokenService.parseAndValidate(refreshToken);
            if (JwtTokenService.isRefreshToken(claims)) {
                return UUID.fromString(claims.getSubject());
            }
        } catch (JwtException | IllegalArgumentException e) {
            // Expired, altered or not a token at all.
        }
        throw signInAgain();
    }

    private static UnauthorizedCredentialsException signInAgain() {
        return new UnauthorizedCredentialsException("Please sign in again");
    }
}
