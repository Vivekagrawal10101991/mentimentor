package com.mentormarketplace.notification.email;

import com.mentormarketplace.notification.NotificationEventType;
import java.util.Map;

public interface EmailTemplateRenderer {
    RenderedEmail render(NotificationEventType eventType, Map<String, String> variables);
}
