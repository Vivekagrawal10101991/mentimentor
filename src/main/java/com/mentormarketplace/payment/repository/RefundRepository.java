package com.mentormarketplace.payment.repository;

import com.mentormarketplace.payment.model.Refund;
import com.mentormarketplace.payment.model.RefundStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface RefundRepository extends JpaRepository<Refund, UUID> {

    @Transactional
    void deleteByPayment_IdIn(Collection<UUID> paymentIds);

    List<Refund> findByPayment_Id(UUID paymentId);

    List<Refund> findByPayment_IdIn(Collection<UUID> paymentIds);

    @Query("""
            select coalesce(sum(r.amount), 0)
            from Refund r
            where r.status = :status
              and r.createdAt >= :fromTs
              and r.createdAt < :toTs
            """)
    Long sumAmountByStatusBetween(
            @Param("status") RefundStatus status,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );
}
