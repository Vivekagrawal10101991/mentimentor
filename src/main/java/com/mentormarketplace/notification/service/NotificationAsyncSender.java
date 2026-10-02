package com.mentormarketplace.notification.service;

import com.mentormarketplace.notification.email.RenderedEmail;
import java.util.UUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Async email sender so booking/payment transactions are never blocked by SMTP.
 */
@Service
public class NotificationAsyncSender implements NotificationEmailDispatcher {

    private final NotificationService notificationService;

    public NotificationAsyncSender(@Lazy NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Override
    @Async("notificationExecutor")
    public void send(UUID deliveryId) {
        notificationService.sendEmailNow(deliveryId);
    }

    @Override
    @Async("notificationExecutor")
    public void sendPrepared(UUID deliveryId, RenderedEmail rendered) {
        notificationService.sendPreparedEmail(deliveryId, rendered);
    }
}
