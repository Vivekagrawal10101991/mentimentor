package com.mentormarketplace.calendar.repository;

import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentorGoogleCalendarConnectionRepository extends JpaRepository<MentorGoogleCalendarConnection, UUID> {

    Optional<MentorGoogleCalendarConnection> findByMentor_Id(UUID mentorId);

    Optional<MentorGoogleCalendarConnection> findByMentor_User_Id(UUID userId);

    boolean existsByMentor_IdAndStatus(
            UUID mentorId,
            com.mentormarketplace.calendar.model.GoogleCalendarConnectionStatus status
    );
}
