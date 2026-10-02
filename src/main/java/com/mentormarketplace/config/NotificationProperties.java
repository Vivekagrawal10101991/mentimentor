package com.mentormarketplace.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.notification")
public record NotificationProperties(
        String appBaseUrl,
        String fromName,
        String supportEmail,
        String supportUrl,
        String privacyUrl,
        String termsUrl,
        String logoUrl,
        boolean emailRemindersWhenCalendarConnected,
        int maxEmailRetries
) {
    /**
     * Content-ID used when the logo is inlined as a MIME attachment (email clients
     * cannot reliably load SVG or localhost URLs).
     */
    public static final String INLINE_LOGO_CONTENT_ID = "mentimentor-logo";

    /**
     * Classpath resource for the email header logo (PNG, white wordmark for dark header).
     */
    public static final String INLINE_LOGO_RESOURCE = "email/mentimentor-logo-email.png";

    public NotificationProperties {
        appBaseUrl = appBaseUrl == null || appBaseUrl.isBlank()
                ? "http://localhost:5173"
                : trimTrailingSlash(appBaseUrl.trim());
        fromName = fromName == null || fromName.isBlank() ? "MentiMentor" : fromName.trim();
        supportEmail = supportEmail == null ? "" : supportEmail.trim();
        supportUrl = supportUrl == null ? "" : supportUrl.trim();
        privacyUrl = privacyUrl == null ? "" : privacyUrl.trim();
        termsUrl = termsUrl == null ? "" : termsUrl.trim();
        logoUrl = logoUrl == null ? "" : logoUrl.trim();
        if (maxEmailRetries <= 0) {
            maxEmailRetries = 3;
        }
    }

    public String absoluteUrl(String path) {
        if (path == null || path.isBlank()) {
            return appBaseUrl;
        }
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        return appBaseUrl + (path.startsWith("/") ? path : "/" + path);
    }

    public String resolvedLogoUrl() {
        if (!logoUrl.isBlank()) {
            return logoUrl;
        }
        // Default: CID so Gmail/etc. show the logo without fetching a remote SVG.
        return "cid:" + INLINE_LOGO_CONTENT_ID;
    }

    private static String trimTrailingSlash(String url) {
        if (url.endsWith("/")) {
            return url.substring(0, url.length() - 1);
        }
        return url;
    }
}
