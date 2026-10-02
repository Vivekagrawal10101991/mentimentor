package com.mentormarketplace.notification.service;

import com.mentormarketplace.notification.email.RenderedEmail;
import java.util.UUID;

public interface NotificationEmailDispatcher {
    void send(UUID deliveryId);

    void sendPrepared(UUID deliveryId, RenderedEmail rendered);
}
