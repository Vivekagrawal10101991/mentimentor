package com.mentormarketplace.tutor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface TutorActivityRepository extends JpaRepository<TutorActivity, Long> {

    List<TutorActivity> findByUser_IdAndDayGreaterThanEqualOrderByDay(UUID userId, LocalDate from);

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into tutor_activity (user_id, day, questions) values (:userId, :day, 1)
            on conflict (user_id, day) do update set questions = tutor_activity.questions + 1
            """)
    void addQuestion(UUID userId, LocalDate day);
}
