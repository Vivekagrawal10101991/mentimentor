package com.mentormarketplace.booking.repository;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.calendar.model.CalendarSyncStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID>, JpaSpecificationExecutor<Booking> {

    List<Booking> findByMentee_Id(UUID menteeId);

    List<Booking> findByMentor_Id(UUID mentorId);

    long countByStatus(BookingStatus status);

    @Query("""
            select count(b) from Booking b
            where b.status = :status
              and b.scheduledTime >= :fromTs
              and b.scheduledTime < :toTs
            """)
    long countByStatusAndScheduledBetween(
            @Param("status") BookingStatus status,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query("""
            select count(b) from Booking b
            where b.createdAt >= :fromTs
              and b.createdAt < :toTs
            """)
    long countCreatedBetween(@Param("fromTs") Instant fromTs, @Param("toTs") Instant toTs);

    @Query("""
            select count(b) from Booking b
            where b.status in :statuses
              and b.scheduledTime >= :fromTs
              and b.scheduledTime < :toTs
            """)
    long countByStatusInAndScheduledBetween(
            @Param("statuses") List<BookingStatus> statuses,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query("""
            select count(b) from Booking b
            where b.status in :statuses
              and b.scheduledTime >= :fromTs
            """)
    long countByStatusInAndScheduledFrom(
            @Param("statuses") List<BookingStatus> statuses,
            @Param("fromTs") Instant fromTs
    );

    long countByCalendarSyncStatus(CalendarSyncStatus calendarSyncStatus);

    @Query("""
            select count(b) from Booking b
            where b.calendarSyncStatus = com.mentormarketplace.calendar.model.CalendarSyncStatus.FAILED
            """)
    long countCalendarSyncFailures();

    @Query("""
            select distinct b from Booking b
            left join fetch b.mentee
            left join fetch b.mentor m
            left join fetch m.user
            where b.status = com.mentormarketplace.booking.model.BookingStatus.confirmed
              and coalesce(b.scheduledTime, b.startTime) >= :fromTs
              and coalesce(b.scheduledTime, b.startTime) < :toTs
            """)
    List<Booking> findConfirmedStartingBetween(
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query("""
            select b from Booking b
            left join fetch b.mentee
            left join fetch b.mentor m
            left join fetch m.user
            where b.calendarSyncStatus = com.mentormarketplace.calendar.model.CalendarSyncStatus.FAILED
            order by b.updatedAt desc
            """)
    List<Booking> findCalendarSyncFailures(Pageable pageable);

    @Query("""
            select b from Booking b
            left join fetch b.mentee
            left join fetch b.mentor m
            left join fetch m.user
            where b.status in (
                com.mentormarketplace.booking.model.BookingStatus.confirmed,
                com.mentormarketplace.booking.model.BookingStatus.started
              )
              and (b.meetingUrl is null or b.meetingUrl = '')
            order by b.scheduledTime asc
            """)
    List<Booking> findSessionsWithoutMeet(Pageable pageable);

    @Query("""
            select distinct b from Booking b
            left join fetch b.mentee
            left join fetch b.mentor m
            left join fetch m.user
            where b.id = :id
            """)
    Optional<Booking> findByIdWithParties(@Param("id") UUID id);

    @Query(
            value = """
                    select distinct b from Booking b
                    left join b.mentee mentee
                    left join b.mentor mentor
                    left join mentor.user mentorUser
                    left join mentor.expertise e
                    where (:status is null or b.status = :status)
                      and (:mentorId is null or mentor.id = :mentorId)
                      and (:menteeId is null or mentee.id = :menteeId)
                      and (:hasFrom = false or b.scheduledTime >= :fromTs)
                      and (:hasTo = false or b.scheduledTime < :toTs)
                      and (:calendarSyncStatus is null or b.calendarSyncStatus = :calendarSyncStatus)
                      and (:category is null
                           or lower(e.category) = lower(cast(:category as string)))
                    """,
            countQuery = """
                    select count(distinct b) from Booking b
                    left join b.mentee mentee
                    left join b.mentor mentor
                    left join mentor.expertise e
                    where (:status is null or b.status = :status)
                      and (:mentorId is null or mentor.id = :mentorId)
                      and (:menteeId is null or mentee.id = :menteeId)
                      and (:hasFrom = false or b.scheduledTime >= :fromTs)
                      and (:hasTo = false or b.scheduledTime < :toTs)
                      and (:calendarSyncStatus is null or b.calendarSyncStatus = :calendarSyncStatus)
                      and (:category is null
                           or lower(e.category) = lower(cast(:category as string)))
                    """
    )
    Page<Booking> searchAdmin(
            @Param("status") BookingStatus status,
            @Param("mentorId") UUID mentorId,
            @Param("menteeId") UUID menteeId,
            @Param("hasFrom") boolean hasFrom,
            @Param("fromTs") Instant fromTs,
            @Param("hasTo") boolean hasTo,
            @Param("toTs") Instant toTs,
            @Param("calendarSyncStatus") CalendarSyncStatus calendarSyncStatus,
            @Param("category") String category,
            Pageable pageable
    );

    @Query("""
            select b from Booking b
            left join fetch b.mentee
            left join fetch b.mentor m
            left join fetch m.user
            where cast(b.id as string) = :q
               or lower(coalesce(b.notes, '')) like lower(concat('%', :q, '%'))
            """)
    List<Booking> searchQuick(@Param("q") String q, Pageable pageable);

    long countByMentor_Id(UUID mentorId);

    long countByMentor_IdAndStatus(UUID mentorId, BookingStatus status);

    long countByMentee_Id(UUID menteeId);

    long countByMentee_IdAndStatus(UUID menteeId, BookingStatus status);
}
