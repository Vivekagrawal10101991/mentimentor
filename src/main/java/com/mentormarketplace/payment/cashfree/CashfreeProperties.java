package com.mentormarketplace.payment.cashfree;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cashfree Payment Gateway + Easy Split configuration.
 * Secrets stay on the backend only — never expose secretKey to the SPA.
 */
@ConfigurationProperties(prefix = "app.cashfree")
public record CashfreeProperties(
        String env,
        String appId,
        String secretKey,
        String apiVersion,
        String webhookSecret,
        String returnUrl,
        boolean enabled
) {
    public CashfreeProperties {
        if (env == null || env.isBlank()) {
            env = "sandbox";
        }
        if (apiVersion == null || apiVersion.isBlank()) {
            apiVersion = "2026-01-01";
        }
        if (returnUrl == null) {
            returnUrl = "";
        }
        if (appId == null) {
            appId = "";
        }
        if (secretKey == null) {
            secretKey = "";
        }
        if (webhookSecret == null) {
            webhookSecret = "";
        }
    }

    public boolean isConfigured() {
        return enabled && appId != null && !appId.isBlank() && secretKey != null && !secretKey.isBlank();
    }

    public boolean isProduction() {
        return "production".equalsIgnoreCase(env) || "prod".equalsIgnoreCase(env);
    }

    public String baseUrl() {
        return isProduction() ? "https://api.cashfree.com/pg" : "https://sandbox.cashfree.com/pg";
    }

    /** Prefer dedicated webhook secret; fall back to client secret per Cashfree HMAC docs. */
    public String signatureSecret() {
        if (webhookSecret != null && !webhookSecret.isBlank()) {
            return webhookSecret;
        }
        return secretKey;
    }

    public String frontendMode() {
        return isProduction() ? "production" : "sandbox";
    }
}
