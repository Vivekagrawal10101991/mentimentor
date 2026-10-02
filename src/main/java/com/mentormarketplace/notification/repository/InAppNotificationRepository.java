package com.mentormarketplace.notification.repository;

import com.mentormarketplace.notification.model.InAppNotification;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InAppNotificationRepository extends JpaRepository<InAppNotification, UUID> {

    Optional<InAppNotification> findByIdempotencyKey(String idempotencyKey);

    List<InAppNotification> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    long countByUserIdAndReadAtIsNull(UUID userId);

    Optional<InAppNotification> findByIdAndUserId(UUID id, UUID userId);

    @Modifying(clearAutomatically = true)
    @Query("""
            update InAppNotification n
            set n.readAt = CURRENT_TIMESTAMP
            where n.userId = :userId and n.readAt is null
            """)
    int markAllRead(@Param("userId") UUID userId);
}
