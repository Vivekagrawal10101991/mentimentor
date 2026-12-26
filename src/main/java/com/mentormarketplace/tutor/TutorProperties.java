package com.mentormarketplace.tutor;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.tutor")
public record TutorProperties(
        String apiKey,
        String model,
        int dailyQuestionLimit,
        int singleClassAccessDays
) {
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
