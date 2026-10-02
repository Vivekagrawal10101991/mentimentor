package com.mentormarketplace.notification.repository;

import com.mentormarketplace.notification.model.UserNotificationPreference;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserNotificationPreferenceRepository extends JpaRepository<UserNotificationPreference, UUID> {
}
