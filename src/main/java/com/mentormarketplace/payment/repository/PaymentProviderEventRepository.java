package com.mentormarketplace.payment.repository;

import com.mentormarketplace.payment.model.PaymentProviderEvent;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentProviderEventRepository extends JpaRepository<PaymentProviderEvent, UUID> {

    Optional<PaymentProviderEvent> findByProviderAndEventId(String provider, String eventId);

    boolean existsByProviderAndEventId(String provider, String eventId);
}
