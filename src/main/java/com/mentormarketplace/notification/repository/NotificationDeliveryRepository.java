package com.mentormarketplace.notification.repository;

import com.mentormarketplace.notification.NotificationDeliveryStatus;
import com.mentormarketplace.notification.model.NotificationDelivery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationDeliveryRepository extends JpaRepository<NotificationDelivery, UUID> {

    Optional<NotificationDelivery> findByIdempotencyKey(String idempotencyKey);

    Page<NotificationDelivery> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("""
            select d from NotificationDelivery d
            where (:status is null or d.status = :status)
            order by d.createdAt desc
            """)
    Page<NotificationDelivery> search(
            @Param("status") NotificationDeliveryStatus status,
            Pageable pageable
    );

    List<NotificationDelivery> findByStatusAndChannelOrderByCreatedAtAsc(
            NotificationDeliveryStatus status,
            com.mentormarketplace.notification.NotificationChannel channel
    );
}
