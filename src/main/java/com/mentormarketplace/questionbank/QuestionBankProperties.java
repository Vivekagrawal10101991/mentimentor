package com.mentormarketplace.questionbank;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.question-bank")
public record QuestionBankProperties(String apiKey, String model) {

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
