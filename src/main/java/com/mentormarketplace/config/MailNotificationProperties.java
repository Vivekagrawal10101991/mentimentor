package com.mentormarketplace.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.mail")
public record MailNotificationProperties(
        boolean enabled,
        String host,
        int port,
        String username,
        String password,
        String from,
        String learningRequestNotifyTo
) {

    public MailNotificationProperties {
        host = host == null ? "" : host.trim();
        username = username == null ? "" : username.trim();
        password = password == null ? "" : password.trim();
        from = from == null ? "" : from.trim();
        learningRequestNotifyTo = learningRequestNotifyTo == null
                ? ""
                : learningRequestNotifyTo.trim();
    }

    public boolean isSmtpConfigured() {
        return enabled
                && !host.isBlank()
                && !username.isBlank()
                && !password.isBlank()
                && !from.isBlank();
    }

    public List<String> notifyRecipients() {
        if (learningRequestNotifyTo.isBlank()) {
            return List.of();
        }
        return Arrays.stream(learningRequestNotifyTo.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
    }
}
