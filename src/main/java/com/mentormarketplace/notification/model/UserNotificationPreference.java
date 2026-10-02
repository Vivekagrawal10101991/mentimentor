package com.mentormarketplace.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Per-user channel preferences. Transactional/required events cannot be disabled
 * via these flags — see {@link com.mentormarketplace.notification.NotificationChannelPolicy}.
 */
@Entity
@Table(name = "user_notification_preferences")
public class UserNotificationPreference {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "email_optional_enabled", nullable = false)
    private boolean emailOptionalEnabled = true;

    @Column(name = "in_app_optional_enabled", nullable = false)
    private boolean inAppOptionalEnabled = true;

    @Column(name = "marketing_enabled", nullable = false)
    private boolean marketingEnabled = false;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public boolean isEmailOptionalEnabled() {
        return emailOptionalEnabled;
    }

    public void setEmailOptionalEnabled(boolean emailOptionalEnabled) {
        this.emailOptionalEnabled = emailOptionalEnabled;
    }

    public boolean isInAppOptionalEnabled() {
        return inAppOptionalEnabled;
    }

    public void setInAppOptionalEnabled(boolean inAppOptionalEnabled) {
        this.inAppOptionalEnabled = inAppOptionalEnabled;
    }

    public boolean isMarketingEnabled() {
        return marketingEnabled;
    }

    public void setMarketingEnabled(boolean marketingEnabled) {
        this.marketingEnabled = marketingEnabled;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
