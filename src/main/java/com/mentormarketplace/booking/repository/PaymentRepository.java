package com.mentormarketplace.booking.repository;

import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, UUID>, JpaSpecificationExecutor<Payment> {

    Optional<Payment> findTopByBooking_IdOrderByCreatedAtDesc(UUID bookingId);

    Optional<Payment> findByPaymentReference(String paymentReference);

    Optional<Payment> findByProviderOrderId(String providerOrderId);

    Page<Payment> findByBookingMenteeId(UUID menteeId, Pageable pageable);

    List<Payment> findByBooking_IdIn(Collection<UUID> bookingIds);

    List<Payment> findByBooking_Id(UUID bookingId);

    @Query("""
            select coalesce(sum(p.amount), 0),
                   coalesce(sum(p.platformFeeAmount), 0),
                   coalesce(sum(p.mentorAmount), 0)
            from Payment p
            where p.status in :statuses
              and coalesce(p.confirmedAt, p.createdAt) >= :fromTs
              and coalesce(p.confirmedAt, p.createdAt) < :toTs
            """)
    Object[] aggregateTerminalPaid(
            @Param("statuses") Collection<PaymentStatus> statuses,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query("""
            select coalesce(sum(p.amount), 0)
            from Payment p
            where p.status in :statuses
              and coalesce(p.confirmedAt, p.createdAt) >= :fromTs
              and coalesce(p.confirmedAt, p.createdAt) < :toTs
            """)
    BigDecimal sumGmv(
            @Param("statuses") Collection<PaymentStatus> statuses,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query("""
            select coalesce(sum(p.platformFeeAmount), 0)
            from Payment p
            where p.status in :statuses
              and coalesce(p.confirmedAt, p.createdAt) >= :fromTs
              and coalesce(p.confirmedAt, p.createdAt) < :toTs
            """)
    BigDecimal sumPlatformFee(
            @Param("statuses") Collection<PaymentStatus> statuses,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query("""
            select coalesce(sum(p.mentorAmount), 0)
            from Payment p
            where p.status in :statuses
              and coalesce(p.confirmedAt, p.createdAt) >= :fromTs
              and coalesce(p.confirmedAt, p.createdAt) < :toTs
            """)
    BigDecimal sumMentorAmount(
            @Param("statuses") Collection<PaymentStatus> statuses,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query(
            value = """
                    select p from Payment p
                    where (:hasFrom = false or coalesce(p.confirmedAt, p.createdAt) >= :fromTs)
                      and (:hasTo = false or coalesce(p.confirmedAt, p.createdAt) < :toTs)
                      and (:status is null or p.status = :status)
                    """,
            countQuery = """
                    select count(p) from Payment p
                    where (:hasFrom = false or coalesce(p.confirmedAt, p.createdAt) >= :fromTs)
                      and (:hasTo = false or coalesce(p.confirmedAt, p.createdAt) < :toTs)
                      and (:status is null or p.status = :status)
                    """
    )
    Page<Payment> searchAdmin(
            @Param("hasFrom") boolean hasFrom,
            @Param("fromTs") Instant fromTs,
            @Param("hasTo") boolean hasTo,
            @Param("toTs") Instant toTs,
            @Param("status") PaymentStatus status,
            Pageable pageable
    );

    @Query("""
            select p from Payment p
            where cast(p.id as string) = :q
               or lower(p.paymentReference) like lower(concat('%', :q, '%'))
               or lower(coalesce(p.providerOrderId, '')) like lower(concat('%', :q, '%'))
            """)
    List<Payment> searchQuick(@Param("q") String q, Pageable pageable);

    @Query("""
            select coalesce(sum(p.amount), 0)
            from Payment p
            where p.booking.mentor.id = :mentorId
              and p.status in :statuses
            """)
    BigDecimal sumAmountForMentor(
            @Param("mentorId") UUID mentorId,
            @Param("statuses") Collection<PaymentStatus> statuses
    );

    @Query("""
            select coalesce(sum(p.platformFeeAmount), 0)
            from Payment p
            where p.booking.mentor.id = :mentorId
              and p.status in :statuses
            """)
    BigDecimal sumPlatformFeeForMentor(
            @Param("mentorId") UUID mentorId,
            @Param("statuses") Collection<PaymentStatus> statuses
    );

    @Query("""
            select coalesce(sum(p.mentorAmount), 0)
            from Payment p
            where p.booking.mentor.id = :mentorId
              and p.status in :statuses
            """)
    BigDecimal sumMentorAmountForMentor(
            @Param("mentorId") UUID mentorId,
            @Param("statuses") Collection<PaymentStatus> statuses
    );

    @Query("""
            select coalesce(sum(p.amount), 0)
            from Payment p
            where p.booking.mentee.id = :menteeId
              and p.status in :statuses
            """)
    BigDecimal sumPaidByMentee(
            @Param("menteeId") UUID menteeId,
            @Param("statuses") Collection<PaymentStatus> statuses
    );

    /** When the mentee last paid for a class that was not cancelled. Package purchases are not included. */
    @Query("""
            select max(coalesce(p.confirmedAt, p.createdAt))
            from Payment p
            where p.booking.mentee.id = :menteeId
              and p.status in :paidStatuses
              and p.booking.status not in :excludedBookingStatuses
            """)
    Optional<Instant> findLatestClassPaymentTime(
            @Param("menteeId") UUID menteeId,
            @Param("paidStatuses") Collection<PaymentStatus> paidStatuses,
            @Param("excludedBookingStatuses") Collection<BookingStatus> excludedBookingStatuses
    );

    /** Payments for the student's classes and packages, newest first. */
    @Query("""
            select p from Payment p
            left join p.booking b
            left join p.learningPackagePurchase k
            where b.mentee.id = :studentId or k.mentee.id = :studentId
            order by p.createdAt desc
            """)
    List<Payment> findForStudent(@Param("studentId") UUID studentId, Limit limit);
}
