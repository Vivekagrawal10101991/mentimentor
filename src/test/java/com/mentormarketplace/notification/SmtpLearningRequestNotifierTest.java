package com.mentormarketplace.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.mentormarketplace.config.MailNotificationProperties;
import com.mentormarketplace.config.NotificationProperties;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.service.NotificationPort;
import com.mentormarketplace.notification.support.LearningRequestAdminEmailVariables;
import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.user.model.User;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SmtpLearningRequestNotifierTest {

    @Mock NotificationPort notificationPort;

    private SmtpLearningRequestNotifier notifier;
    private NotificationProperties notificationProperties;

    @BeforeEach
    void setUp() {
        notificationProperties = new NotificationProperties(
                "https://mentimentor.com",
                "MentiMentor",
                "support@mentimentor.com",
                "",
                "",
                "",
                "",
                false,
                3
        );
        MailNotificationProperties mail = new MailNotificationProperties(
                true,
                "smtp.gmail.com",
                587,
                "ops@example.com",
                "secret",
                "ops@example.com",
                "admin1@example.com, admin2@example.com"
        );
        notifier = new SmtpLearningRequestNotifier(
                mail,
                notificationPort,
                new LearningRequestAdminEmailVariables(notificationProperties)
        );
    }

    @Test
    void dispatchesBrandedAdminEventToConfiguredRecipients() {
        User mentee = mentee("Anmol", "Dubey", "learner@example.com");
        LearningRequest request = request(mentee, "Finance", "Personal Finance", "online");

        notifier.notifyNewLearningRequest(mentee, request);

        ArgumentCaptor<NotificationDispatchRequest> cap =
                ArgumentCaptor.forClass(NotificationDispatchRequest.class);
        verify(notificationPort).notify(cap.capture());
        NotificationDispatchRequest dispatch = cap.getValue();

        assertEquals(NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN, dispatch.eventType());
        assertEquals(List.of("admin1@example.com", "admin2@example.com"), dispatch.recipientEmails());
        assertTrue(dispatch.recipientUserIds().isEmpty());
        assertEquals(NotificationRelatedEntityType.LEARNING_REQUEST, dispatch.relatedEntityType());
        assertEquals(request.getId(), dispatch.relatedEntityId());
        assertEquals("/admin/overview", dispatch.actionPath());
        assertEquals("Anmol Dubey", dispatch.variables().get("learnerName"));
        assertEquals("learner@example.com", dispatch.variables().get("learnerEmail"));
        assertEquals("Personal Finance", dispatch.variables().get("subject"));
        assertEquals("Finance", dispatch.variables().get("category"));
        assertEquals("Online", dispatch.variables().get("sessionMode"));
        assertEquals("https://mentimentor.com/admin/overview", dispatch.variables().get("adminUrl"));
        assertFalse(dispatch.variables().containsKey("academicLevel"));
    }

    @Test
    void omitsEmptyOptionalFields() {
        User mentee = mentee("Sam", "", "sam@example.com");
        LearningRequest request = request(mentee, "Math", "Algebra", "offline");
        request.setCurrentLevel("Class 10");
        request.setPreferredSchedule("Weekends");
        request.setOtherDescription("Need help with equations");

        notifier.notifyNewLearningRequest(mentee, request);

        ArgumentCaptor<NotificationDispatchRequest> cap =
                ArgumentCaptor.forClass(NotificationDispatchRequest.class);
        verify(notificationPort).notify(cap.capture());
        var vars = cap.getValue().variables();
        assertEquals("Class 10", vars.get("academicLevel"));
        assertEquals("Weekends", vars.get("preferredSchedule"));
        assertEquals("Need help with equations", vars.get("learnerMessage"));
        assertFalse(vars.containsKey("goals"));
        assertFalse(vars.containsKey("locationPreference"));
    }

    @Test
    void skipsWhenNoRecipientsConfigured() {
        MailNotificationProperties emptyMail = new MailNotificationProperties(
                true, "smtp.gmail.com", 587, "a", "b", "a", ""
        );
        notifier = new SmtpLearningRequestNotifier(
                emptyMail,
                notificationPort,
                new LearningRequestAdminEmailVariables(notificationProperties)
        );
        User mentee = mentee("A", "B", "a@b.com");
        notifier.notifyNewLearningRequest(mentee, request(mentee, "X", "Y", "online"));
        verify(notificationPort, never()).notify(any());
    }

    @Test
    void swallowsNotificationPortFailures() {
        org.mockito.Mockito.doThrow(new RuntimeException("boom")).when(notificationPort).notify(any());
        User mentee = mentee("A", "B", "a@b.com");
        notifier.notifyNewLearningRequest(mentee, request(mentee, "X", "Y", "online"));
        verify(notificationPort, times(1)).notify(any());
    }

    private static User mentee(String first, String last, String email) {
        User u = new User();
        u.setFirstName(first);
        u.setLastName(last);
        u.setEmail(email);
        return u;
    }

    private static LearningRequest request(User mentee, String category, String subcategory, String mode) {
        LearningRequest r = new LearningRequest();
        try {
            var idField = LearningRequest.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(r, UUID.randomUUID());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        r.setMentee(mentee);
        r.setCategory(category);
        r.setSubcategory(subcategory);
        r.setMode(mode);
        r.setScheduleType("later");
        r.setStatus("PENDING");
        return r;
    }
}
