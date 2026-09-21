package com.mentormarketplace.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.session")
public record SessionProperties(
        int joinEarlyMinutes,
        int joinLateMinutes,
        int defaultDurationMinutes
) {
    public SessionProperties {
        if (joinEarlyMinutes < 0) {
            joinEarlyMinutes = 10;
        }
        if (joinLateMinutes < 0) {
            joinLateMinutes = 30;
        }
        if (defaultDurationMinutes <= 0) {
            defaultDurationMinutes = 60;
        }
    }
}
