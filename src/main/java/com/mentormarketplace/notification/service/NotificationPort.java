package com.mentormarketplace.notification.service;

import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import java.util.UUID;

/**
 * Port for emitting transactional notifications from business services.
 * Implementations must never throw into booking/payment/admin flows.
 */
public interface NotificationPort {
    void notify(NotificationDispatchRequest request);

    void retryEmailDelivery(UUID deliveryId);
}
