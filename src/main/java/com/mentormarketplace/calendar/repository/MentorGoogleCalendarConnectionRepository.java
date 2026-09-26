package com.mentormarketplace.calendar.repository;

import com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MentorGoogleCalendarConnectionRepository extends JpaRepository<MentorGoogleCalendarConnection, UUID> {

    Optional<MentorGoogleCalendarConnection> findByMentor_Id(UUID mentorId);

    Optional<MentorGoogleCalendarConnection> findByMentor_User_Id(UUID userId);

    boolean existsByMentor_IdAndStatus(
            UUID mentorId,
            GoogleCalendarConnectionStatus status
    );

    long countByStatus(GoogleCalendarConnectionStatus status);

    @Query("""
            select c from MentorGoogleCalendarConnection c
            left join fetch c.mentor m
            left join fetch m.user
            where c.status = :status
            order by c.updatedAt desc
            """)
    List<MentorGoogleCalendarConnection> findByStatusWithMentor(
            @Param("status") GoogleCalendarConnectionStatus status,
            Pageable pageable
    );

    @Query("""
            select c from MentorGoogleCalendarConnection c
            left join fetch c.mentor m
            left join fetch m.user
            where c.status = com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus.REQUIRES_REAUTH
            order by c.updatedAt desc
            """)
    List<MentorGoogleCalendarConnection> findRequiresReauth(Pageable pageable);
}
