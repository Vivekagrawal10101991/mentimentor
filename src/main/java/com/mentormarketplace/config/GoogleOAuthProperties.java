package com.mentormarketplace.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Google OAuth settings.
 * <p>
 * {@code clientId} is shared by Sign-In (ID token) and Calendar authorization-code flow.
 * {@code clientSecret} is backend-only and used solely for Calendar OAuth token exchange.
 */
@ConfigurationProperties(prefix = "app.google")
public record GoogleOAuthProperties(
        String clientId,
        String clientSecret,
        String oauthRedirectUri,
        String oauthTokenEncryptionKey,
        String frontendBaseUrl
) {
    public GoogleOAuthProperties {
        if (clientId == null) {
            clientId = "";
        }
        if (clientSecret == null) {
            clientSecret = "";
        }
        if (oauthRedirectUri == null) {
            oauthRedirectUri = "";
        }
        if (oauthTokenEncryptionKey == null) {
            oauthTokenEncryptionKey = "";
        }
        if (frontendBaseUrl == null || frontendBaseUrl.isBlank()) {
            frontendBaseUrl = "http://localhost:5173";
        }
    }

    public boolean isCalendarOAuthConfigured() {
        return !clientId.isBlank()
                && !clientSecret.isBlank()
                && !oauthRedirectUri.isBlank()
                && !oauthTokenEncryptionKey.isBlank();
    }
}
