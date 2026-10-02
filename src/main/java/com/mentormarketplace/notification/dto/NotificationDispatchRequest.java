package com.mentormarketplace.notification.dto;

import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.NotificationRelatedEntityType;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Request to emit a business notification event to one or more recipients.
 */
public final class NotificationDispatchRequest {

    private final NotificationEventType eventType;
    private final List<UUID> recipientUserIds;
    private final List<String> recipientEmails;
    private final NotificationRelatedEntityType relatedEntityType;
    private final UUID relatedEntityId;
    private final String actionPath;
    private final Map<String, String> variables;
    private final boolean calendarAlreadyHandled;
    private final boolean forceEmailReminder;

    private NotificationDispatchRequest(Builder builder) {
        this.eventType = builder.eventType;
        this.recipientUserIds = List.copyOf(builder.recipientUserIds);
        this.recipientEmails = List.copyOf(builder.recipientEmails);
        this.relatedEntityType = builder.relatedEntityType == null
                ? NotificationRelatedEntityType.NONE
                : builder.relatedEntityType;
        this.relatedEntityId = builder.relatedEntityId;
        this.actionPath = builder.actionPath;
        this.variables = Collections.unmodifiableMap(new LinkedHashMap<>(builder.variables));
        this.calendarAlreadyHandled = builder.calendarAlreadyHandled;
        this.forceEmailReminder = builder.forceEmailReminder;
    }

    public NotificationEventType eventType() {
        return eventType;
    }

    public List<UUID> recipientUserIds() {
        return recipientUserIds;
    }

    /** Direct email addresses (ops/admin) that may not map to app users. */
    public List<String> recipientEmails() {
        return recipientEmails;
    }

    public NotificationRelatedEntityType relatedEntityType() {
        return relatedEntityType;
    }

    public UUID relatedEntityId() {
        return relatedEntityId;
    }

    public String actionPath() {
        return actionPath;
    }

    public Map<String, String> variables() {
        return variables;
    }

    public boolean calendarAlreadyHandled() {
        return calendarAlreadyHandled;
    }

    public boolean forceEmailReminder() {
        return forceEmailReminder;
    }

    public static Builder builder(NotificationEventType eventType) {
        return new Builder(eventType);
    }

    public static final class Builder {
        private final NotificationEventType eventType;
        private List<UUID> recipientUserIds = List.of();
        private List<String> recipientEmails = List.of();
        private NotificationRelatedEntityType relatedEntityType;
        private UUID relatedEntityId;
        private String actionPath;
        private final Map<String, String> variables = new LinkedHashMap<>();
        private boolean calendarAlreadyHandled;
        private boolean forceEmailReminder;

        private Builder(NotificationEventType eventType) {
            this.eventType = eventType;
        }

        public Builder recipients(UUID... userIds) {
            this.recipientUserIds = userIds == null ? List.of() : List.of(userIds);
            return this;
        }

        public Builder recipients(List<UUID> userIds) {
            this.recipientUserIds = userIds == null ? List.of() : List.copyOf(userIds);
            return this;
        }

        public Builder recipientEmails(String... emails) {
            this.recipientEmails = emails == null ? List.of() : List.of(emails);
            return this;
        }

        public Builder recipientEmails(List<String> emails) {
            this.recipientEmails = emails == null ? List.of() : List.copyOf(emails);
            return this;
        }

        public Builder related(NotificationRelatedEntityType type, UUID id) {
            this.relatedEntityType = type;
            this.relatedEntityId = id;
            return this;
        }

        public Builder actionPath(String actionPath) {
            this.actionPath = actionPath;
            return this;
        }

        public Builder var(String key, String value) {
            if (key != null && !key.isBlank() && value != null) {
                this.variables.put(key, value);
            }
            return this;
        }

        public Builder variables(Map<String, String> vars) {
            if (vars != null) {
                this.variables.putAll(vars);
            }
            return this;
        }

        public Builder calendarAlreadyHandled(boolean value) {
            this.calendarAlreadyHandled = value;
            return this;
        }

        public Builder forceEmailReminder(boolean value) {
            this.forceEmailReminder = value;
            return this;
        }

        public NotificationDispatchRequest build() {
            if (eventType == null) {
                throw new IllegalArgumentException("eventType is required");
            }
            return new NotificationDispatchRequest(this);
        }
    }
}
