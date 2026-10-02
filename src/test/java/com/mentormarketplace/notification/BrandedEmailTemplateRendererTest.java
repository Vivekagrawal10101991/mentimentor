package com.mentormarketplace.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mentormarketplace.config.NotificationProperties;
import com.mentormarketplace.notification.email.BrandedEmailTemplateRenderer;
import com.mentormarketplace.notification.email.RenderedEmail;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BrandedEmailTemplateRendererTest {

    private BrandedEmailTemplateRenderer renderer;

    @BeforeEach
    void setUp() {
        renderer = new BrandedEmailTemplateRenderer(new NotificationProperties(
                "https://mentimentor.com",
                "MentiMentor",
                "support@mentimentor.com",
                "",
                "https://mentimentor.com/privacy",
                "https://mentimentor.com/terms",
                "",
                false,
                3
        ));
    }

    @Test
    void brandingUsesInlineCidLogoByDefault() {
        RenderedEmail email = renderer.render(
                NotificationEventType.LEARNING_REQUEST_CREATED,
                Map.of("subject", "Personal Finance", "sessionMode", "online")
        );
        assertTrue(email.htmlBody().contains("cid:mentimentor-logo"));
        assertFalse(email.htmlBody().contains(".svg"));
    }

    @Test
    void bookingConfirmedUsesAppBaseUrlAndEscapesHtml() {
        RenderedEmail email = renderer.render(
                NotificationEventType.BOOKING_CONFIRMED,
                Map.of(
                        "mentorName", "Priya <script>",
                        "subject", "Cooking",
                        "sessionDate", "Saturday, October 4",
                        "sessionTime", "7:00 PM",
                        "timezone", "IST",
                        "duration", "60 minutes",
                        "sessionMode", "Online",
                        "sessionUrl", "https://mentimentor.com/bookings/abc/session"
                )
        );
        assertTrue(email.subject().contains("Priya"));
        assertTrue(email.subject().contains("confirmed"));
        assertTrue(email.htmlBody().contains("https://mentimentor.com/bookings/abc/session"));
        assertTrue(email.htmlBody().contains("Priya &lt;script&gt;"));
        assertFalse(email.htmlBody().contains("<script>"));
        assertTrue(email.plainTextBody().contains("View Session"));
        assertTrue(email.plainTextBody().contains("https://mentimentor.com/bookings/abc/session"));
    }

    @Test
    void learningRequestAdminUsesBrandedWrapperAndOmitsEmptyFields() {
        RenderedEmail email = renderer.render(
                NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN,
                Map.of(
                        "learnerName", "Anmol",
                        "learnerEmail", "anmol@example.com",
                        "subject", "Personal Finance",
                        "category", "Finance",
                        "sessionMode", "Online",
                        "createdAt", "2 Oct 2026, 1:20 PM IST",
                        "requestId", "req-123",
                        "adminUrl", "https://mentimentor.com/admin/overview"
                )
        );
        assertEquals("New learning request on MentiMentor", email.subject());
        assertTrue(email.htmlBody().contains("A learner is looking for a mentor"));
        assertTrue(email.htmlBody().contains("NEW LEARNING REQUEST")
                || email.htmlBody().toLowerCase().contains("new learning request"));
        assertTrue(email.htmlBody().contains("Anmol"));
        assertTrue(email.htmlBody().contains("anmol@example.com"));
        assertTrue(email.htmlBody().contains("Personal Finance"));
        assertTrue(email.htmlBody().contains("cid:mentimentor-logo"));
        assertTrue(email.htmlBody().contains("https://mentimentor.com/admin/overview"));
        assertTrue(email.htmlBody().contains("View Learning Request"));
        assertFalse(email.htmlBody().contains("Academic Level"));
        assertFalse(email.htmlBody().contains("N/A"));
        assertFalse(email.htmlBody().contains("null"));
        assertTrue(email.plainTextBody().contains("Learner: Anmol"));
        assertTrue(email.plainTextBody().contains("View Learning Request: https://mentimentor.com/admin/overview"));
        assertTrue(email.plainTextBody().contains("Request ID: req-123"));
    }

    @Test
    void learningRequestAdminIncludesOptionalMessageAndLevelWhenPresent() {
        RenderedEmail email = renderer.render(
                NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN,
                Map.of(
                        "learnerName", "Sam",
                        "learnerEmail", "sam@example.com",
                        "subject", "Algebra",
                        "category", "Math",
                        "academicLevel", "Class 10",
                        "sessionMode", "Online",
                        "learnerMessage", "Need help with <equations>",
                        "adminUrl", "https://mentimentor.com/admin/overview"
                )
        );
        assertTrue(email.htmlBody().contains("Academic Level"));
        assertTrue(email.htmlBody().contains("Class 10"));
        assertTrue(email.htmlBody().contains("Message"));
        assertTrue(email.htmlBody().contains("Need help with &lt;equations&gt;"));
        assertFalse(email.htmlBody().contains("<equations>"));
    }

    @Test
    void channelPolicyMarksTransactionalRequired() {
        assertTrue(NotificationChannelPolicy.isTransactionalRequired(NotificationEventType.BOOKING_CONFIRMED));
        assertTrue(NotificationChannelPolicy.isTransactionalRequired(
                NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN));
        assertTrue(NotificationChannelPolicy.includes(
                NotificationEventType.BOOKING_CONFIRMED, NotificationChannel.EMAIL));
        assertTrue(NotificationChannelPolicy.includes(
                NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN, NotificationChannel.EMAIL));
        assertFalse(NotificationChannelPolicy.includes(
                NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN, NotificationChannel.IN_APP));
        assertTrue(NotificationChannelPolicy.includes(
                NotificationEventType.BOOKING_CONFIRMED, NotificationChannel.CALENDAR));
        assertFalse(NotificationChannelPolicy.includes(
                NotificationEventType.SESSION_REMINDER_10M, NotificationChannel.EMAIL));
    }

    @Test
    void rescheduleShowsOldAndNewTimes() {
        RenderedEmail email = renderer.render(
                NotificationEventType.BOOKING_RESCHEDULED,
                Map.of(
                        "mentorName", "Priya",
                        "subject", "Math",
                        "oldDate", "Saturday",
                        "oldTime", "7:00 PM",
                        "newDate", "Sunday",
                        "newTime", "6:00 PM",
                        "timezone", "IST",
                        "sessionUrl", "https://mentimentor.com/bookings/x/session"
                )
        );
        assertEquals("Your MentiMentor session has been rescheduled", email.subject());
        assertTrue(email.htmlBody().contains("Saturday"));
        assertTrue(email.htmlBody().contains("Sunday"));
        assertTrue(email.plainTextBody().contains("Previously"));
    }
}
