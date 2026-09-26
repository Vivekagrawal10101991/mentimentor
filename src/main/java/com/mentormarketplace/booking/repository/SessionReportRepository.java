package com.mentormarketplace.booking.repository;

import com.mentormarketplace.booking.model.SessionReport;
import com.mentormarketplace.booking.model.SessionReportStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionReportRepository extends JpaRepository<SessionReport, UUID>, JpaSpecificationExecutor<SessionReport> {

    long countByStatus(SessionReportStatus status);

    List<SessionReport> findByBooking_Id(UUID bookingId);

    @Query("""
            select distinct r from SessionReport r
            left join fetch r.booking b
            left join fetch b.mentee
            left join fetch b.mentor m
            left join fetch m.user
            left join fetch r.reporter
            where r.id = :id
            """)
    Optional<SessionReport> findByIdWithDetails(@Param("id") UUID id);

    @Query(
            value = """
                    select r from SessionReport r
                    where (:status is null or r.status = :status)
                      and (:priority is null or r.priority = :priority)
                      and (:assignedAdminId is null or r.assignedAdminId = :assignedAdminId)
                    """,
            countQuery = """
                    select count(r) from SessionReport r
                    where (:status is null or r.status = :status)
                      and (:priority is null or r.priority = :priority)
                      and (:assignedAdminId is null or r.assignedAdminId = :assignedAdminId)
                    """
    )
    Page<SessionReport> searchAdmin(
            @Param("status") SessionReportStatus status,
            @Param("priority") com.mentormarketplace.booking.model.SessionReportPriority priority,
            @Param("assignedAdminId") UUID assignedAdminId,
            Pageable pageable
    );

    @Query("""
            select r from SessionReport r
            left join fetch r.booking
            left join fetch r.reporter
            where cast(r.id as string) = :q
               or lower(coalesce(r.details, '')) like lower(concat('%', :q, '%'))
            """)
    List<SessionReport> searchQuick(@Param("q") String q, Pageable pageable);
}
