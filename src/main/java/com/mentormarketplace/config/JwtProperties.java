package com.mentormarketplace.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        String issuer,
        Duration accessTokenTtl,
        /** Admins cannot renew a session, so this is how long they stay signed in. */
        Duration adminAccessTokenTtl,
        Duration refreshTokenTtl
) {
}
