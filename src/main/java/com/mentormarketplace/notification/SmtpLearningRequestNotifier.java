package com.mentormarketplace.notification;

import com.mentormarketplace.config.MailNotificationProperties;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.service.NotificationPort;
import com.mentormarketplace.notification.support.LearningRequestAdminEmailVariables;
import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.user.model.User;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Ops/admin alert when a mentee submits a learning request.
 * Uses the shared branded {@link NotificationPort} pipeline (SMTP, delivery log, retries)
 * with recipients from {@code MAIL_LEARNING_REQUEST_NOTIFY_TO}.
 */
@Service
public class SmtpLearningRequestNotifier implements LearningRequestNotifier {

    private static final Logger log = LoggerFactory.getLogger(SmtpLearningRequestNotifier.class);

    private final MailNotificationProperties mailProperties;
    private final NotificationPort notificationService;
    private final LearningRequestAdminEmailVariables adminEmailVariables;

    public SmtpLearningRequestNotifier(
            MailNotificationProperties mailProperties,
            NotificationPort notificationService,
            LearningRequestAdminEmailVariables adminEmailVariables
    ) {
        this.mailProperties = mailProperties;
        this.notificationService = notificationService;
        this.adminEmailVariables = adminEmailVariables;
    }

    @Override
    public void notifyNewLearningRequest(User mentee, LearningRequest request) {
        List<String> recipients = mailProperties.notifyRecipients();
        if (recipients.isEmpty()) {
            log.warn("Skipping learning-request admin email: no recipients configured");
            return;
        }
        if (request == null || request.getId() == null) {
            log.warn("Skipping learning-request admin email: request missing id");
            return;
        }

        try {
            Map<String, String> vars = adminEmailVariables.forRequest(mentee, request);
            notificationService.notify(NotificationDispatchRequest.builder(
                            NotificationEventType.LEARNING_REQUEST_CREATED_ADMIN)
                    .recipientEmails(recipients)
                    .related(NotificationRelatedEntityType.LEARNING_REQUEST, request.getId())
                    .actionPath(LearningRequestAdminEmailVariables.ADMIN_CTA_PATH)
                    .variables(vars)
                    .build());
            log.info(
                    "Queued MENTIMENTOR learning-request admin notification for request {} to {}",
                    request.getId(),
                    recipients
            );
        } catch (Exception ex) {
            // Never fail the learning request because email dispatch failed.
            log.error(
                    "Failed to queue MENTIMENTOR learning-request admin email to {}: {}",
                    recipients,
                    ex.getMessage(),
                    ex
            );
        }
    }
}
