package com.mentormarketplace.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.config.MailNotificationProperties;
import com.mentormarketplace.config.NotificationProperties;
import com.mentormarketplace.notification.NotificationChannel;
import com.mentormarketplace.notification.NotificationDeliveryStatus;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.NotificationRelatedEntityType;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.email.BrandedEmailTemplateRenderer;
import com.mentormarketplace.notification.email.RenderedEmail;
import com.mentormarketplace.notification.model.InAppNotification;
import com.mentormarketplace.notification.model.NotificationDelivery;
import com.mentormarketplace.notification.repository.InAppNotificationRepository;
import com.mentormarketplace.notification.repository.NotificationDeliveryRepository;
import com.mentormarketplace.notification.repository.UserNotificationPreferenceRepository;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock InAppNotificationRepository inAppRepository;
    @Mock NotificationDeliveryRepository deliveryRepository;
    @Mock UserNotificationPreferenceRepository preferenceRepository;
    @Mock UserRepository userRepository;
    @Mock JavaMailSender mailSender;

    NotificationService service;
    UUID userId;
    java.util.concurrent.atomic.AtomicInteger asyncCalls;

    @BeforeEach
    void setUp() {
        NotificationProperties props = new NotificationProperties(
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
                false, "", 587, "", "", "", ""
        );
        asyncCalls = new java.util.concurrent.atomic.AtomicInteger();
        NotificationEmailDispatcher noopDispatcher = new NotificationEmailDispatcher() {
            @Override
            public void send(UUID deliveryId) {
                asyncCalls.incrementAndGet();
            }

            @Override
            public void sendPrepared(UUID deliveryId, RenderedEmail rendered) {
                asyncCalls.incrementAndGet();
            }
        };
        service = new NotificationService(
                inAppRepository,
                deliveryRepository,
                preferenceRepository,
                userRepository,
                new BrandedEmailTemplateRenderer(props),
                mailSender,
                mail,
                props,
                noopDispatcher
        );
        userId = UUID.randomUUID();
        when(deliveryRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        org.mockito.Mockito.lenient().when(inAppRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        org.mockito.Mockito.lenient().when(inAppRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        org.mockito.Mockito.lenient().when(deliveryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void bookingConfirmedCreatesInAppAndQueuesEmailWithoutSendingWhenSmtpOff() {
        User u = new User();
        try {
            var idField = User.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(u, userId);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        u.setEmail("learner@example.com");
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));

        UUID bookingId = UUID.randomUUID();
        service.notify(NotificationDispatchRequest.builder(NotificationEventType.BOOKING_CONFIRMED)
                .recipients(userId)
                .related(NotificationRelatedEntityType.BOOKING, bookingId)
                .actionPath("/bookings/" + bookingId + "/session")
                .var("mentorName", "Priya")
                .var("subject", "Cooking")
                .var("sessionDate", "Saturday")
                .var("sessionTime", "7:00 PM")
                .var("timezone", "IST")
                .var("duration", "60 minutes")
                .var("sessionMode", "Online")
                .calendarAlreadyHandled(true)
                .build());

        ArgumentCaptor<InAppNotification> inAppCap = ArgumentCaptor.forClass(InAppNotification.class);
        verify(inAppRepository).save(inAppCap.capture());
        assertEquals(NotificationEventType.BOOKING_CONFIRMED, inAppCap.getValue().getEventType());
        assertTrue(inAppCap.getValue().getTitle().toLowerCase().contains("confirmed")
                || inAppCap.getValue().getTitle().contains("Priya"));

        ArgumentCaptor<NotificationDelivery> delCap = ArgumentCaptor.forClass(NotificationDelivery.class);
        verify(deliveryRepository, org.mockito.Mockito.atLeast(2)).save(delCap.capture());
        assertTrue(delCap.getAllValues().stream()
                .anyMatch(d -> d.getChannel() == NotificationChannel.IN_APP
                        && d.getStatus() == NotificationDeliveryStatus.SENT));
        assertTrue(delCap.getAllValues().stream()
                .anyMatch(d -> d.getChannel() == NotificationChannel.EMAIL));
        // SMTP disabled — async still scheduled with prepared body; send will mark FAILED/skip later
        verify(mailSender, never()).send(any(jakarta.mail.internet.MimeMessage.class));
    }

    @Test
    void duplicateEventIsIdempotentForInApp() {
        User u = new User();
        try {
            var idField = User.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(u, userId);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        u.setEmail("learner@example.com");
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
        when(inAppRepository.findByIdempotencyKey(any())).thenReturn(Optional.of(new InAppNotification()));

        UUID bookingId = UUID.randomUUID();
        service.notify(NotificationDispatchRequest.builder(NotificationEventType.BOOKING_CANCELLED)
                .recipients(userId)
                .related(NotificationRelatedEntityType.BOOKING, bookingId)
                .var("mentorName", "Priya")
                .var("sessionDate", "Sat")
                .var("sessionTime", "7pm")
                .var("refundOrPackageMessage", "Package credit applied.")
                .build());

        verify(inAppRepository, never()).save(any());
    }

    @Test
    void adminLearningRequestQueuesEmailToConfiguredAddresses() {
        UUID requestId = UUID.randomUUID();
        when(userRepository.findByEmailIgnoreCase("ops@example.com")).thenReturn(Optional.empty());

        service.notify(NotificationDispatchRequest.builder(NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN)
                .recipientEmails("ops@example.com")
                .related(NotificationRelatedEntityType.LEARNING_REQUEST, requestId)
                .actionPath("/admin/overview")
                .var("learnerName", "Anmol")
                .var("learnerEmail", "learner@example.com")
                .var("subject", "Finance")
                .var("adminUrl", "https://mentimentor.com/admin/overview")
                .build());

        ArgumentCaptor<NotificationDelivery> delCap = ArgumentCaptor.forClass(NotificationDelivery.class);
        verify(deliveryRepository, org.mockito.Mockito.atLeastOnce()).save(delCap.capture());
        NotificationDelivery emailDelivery = delCap.getAllValues().stream()
                .filter(d -> d.getChannel() == NotificationChannel.EMAIL)
                .findFirst()
                .orElseThrow();
        assertEquals("ops@example.com", emailDelivery.getRecipientAddress());
        assertEquals(NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN, emailDelivery.getEventType());
        assertEquals(NotificationRelatedEntityType.LEARNING_REQUEST, emailDelivery.getRelatedEntityType());
        assertEquals(requestId, emailDelivery.getRelatedEntityId());
        assertEquals(NotificationDeliveryStatus.PENDING, emailDelivery.getStatus());
        assertTrue(emailDelivery.getSubject().contains("learning request"));
        assertTrue(emailDelivery.getHtmlBody().contains("cid:mentimentor-logo"));
        assertTrue(emailDelivery.getHtmlBody().contains("https://mentimentor.com/admin/overview"));
        assertEquals(1, asyncCalls.get());
        verify(inAppRepository, never()).save(any());
    }

    @Test
    void adminLearningRequestIsIdempotentOnRetry() {
        UUID requestId = UUID.randomUUID();
        when(userRepository.findByEmailIgnoreCase("ops@example.com")).thenReturn(Optional.empty());
        NotificationDelivery existing = new NotificationDelivery();
        existing.setStatus(NotificationDeliveryStatus.SENT);
        when(deliveryRepository.findByIdempotencyKey(any())).thenReturn(Optional.of(existing));

        service.notify(NotificationDispatchRequest.builder(NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN)
                .recipientEmails("ops@example.com")
                .related(NotificationRelatedEntityType.LEARNING_REQUEST, requestId)
                .var("learnerName", "Anmol")
                .var("adminUrl", "https://mentimentor.com/admin/overview")
                .build());

        verify(deliveryRepository, never()).save(any());
        assertEquals(0, asyncCalls.get());
    }
}
