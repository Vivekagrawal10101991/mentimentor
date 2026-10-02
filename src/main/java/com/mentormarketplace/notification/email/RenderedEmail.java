package com.mentormarketplace.notification.email;

public record RenderedEmail(
        String subject,
        String htmlBody,
        String plainTextBody
) {
}
