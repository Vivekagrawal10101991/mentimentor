package com.mentormarketplace.progress;

import com.mentormarketplace.booking.model.Booking;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ClassFeedbackRepository extends JpaRepository<ClassFeedback, Long> {

    Optional<ClassFeedback> findByBooking_Id(UUID bookingId);

    @Query("""
            select b from Booking b join fetch b.mentee
            where b.mentor.user.id = :mentorUserId
              and b.status = com.mentormarketplace.booking.model.BookingStatus.completed
              and not exists (select 1 from ClassFeedback f where f.booking = b)
            order by coalesce(b.startTime, b.scheduledTime, b.createdAt) desc
            """)
    List<Booking> findClassesToRate(UUID mentorUserId, Limit limit);

    @Query("""
            select f from ClassFeedback f join fetch f.booking b join fetch b.mentee
            where b.mentor.user.id = :mentorUserId
            order by f.id desc
            """)
    List<ClassFeedback> findGiven(UUID mentorUserId, Limit limit);

    @Query("""
            select f from ClassFeedback f join fetch f.booking b join fetch b.mentor m join fetch m.user
            where b.mentee.id = :studentId and f.createdAt >= :since
            order by coalesce(b.startTime, b.scheduledTime, b.createdAt) desc
            """)
    List<ClassFeedback> findForStudent(UUID studentId, Instant since);
}
