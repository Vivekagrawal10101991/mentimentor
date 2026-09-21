package com.mentormarketplace.mentor.availability.schedule.repository;

import com.mentormarketplace.mentor.availability.schedule.model.MentorWeeklyAvailabilityWindow;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentorWeeklyAvailabilityWindowRepository
        extends JpaRepository<MentorWeeklyAvailabilityWindow, UUID> {

    List<MentorWeeklyAvailabilityWindow> findByMentor_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(UUID mentorId);

    List<MentorWeeklyAvailabilityWindow> findByMentor_IdOrderByDayOfWeekAscStartTimeAsc(UUID mentorId);

    void deleteByMentor_Id(UUID mentorId);
}
