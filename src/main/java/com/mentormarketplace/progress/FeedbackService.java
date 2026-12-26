package com.mentormarketplace.progress;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Mentors rate a student once for each class that took place. */
@Service
public class FeedbackService {

    private static final Limit SHOWN = Limit.of(20);
    private static final Duration EDITABLE_FOR = Duration.ofDays(7);

    private final ClassFeedbackRepository feedback;
    private final BookingRepository bookings;

    public FeedbackService(ClassFeedbackRepository feedback, BookingRepository bookings) {
        this.feedback = feedback;
        this.bookings = bookings;
    }

    @Transactional(readOnly = true)
    public FeedbackDtos.Overview overview(UUID mentorUserId) {
        return new FeedbackDtos.Overview(
                feedback.findClassesToRate(mentorUserId, SHOWN).stream()
                        .map(b -> new FeedbackDtos.ClassToRate(
                                b.getId(), studentName(b), FeedbackDtos.classTime(b)))
                        .toList(),
                feedback.findGiven(mentorUserId, SHOWN).stream().map(FeedbackService::toGiven).toList());
    }

    @Transactional
    public FeedbackDtos.Given rate(UUID mentorUserId, UUID bookingId, FeedbackDtos.RateRequest request) {
        Booking booking = bookings.findById(bookingId)
                .filter(b -> b.getMentor().getUser().getId().equals(mentorUserId))
                .orElseThrow(() -> new ResourceNotFoundException("Class not found"));
        if (booking.getStatus() != BookingStatus.completed) {
            throw new BadRequestException("You can rate a student after the class is marked complete");
        }
        ClassFeedback entry = feedback.findByBooking_Id(bookingId).orElseGet(() -> new ClassFeedback(booking));
        if (!isEditable(entry)) {
            throw new BadRequestException("Feedback can be changed for 7 days after it is given");
        }
        entry.rate(request.ratings(), request.comment() == null ? "" : request.comment().strip());
        try {
            return toGiven(feedback.saveAndFlush(entry));
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This class has just been rated");
        }
    }

    private static FeedbackDtos.Given toGiven(ClassFeedback f) {
        return new FeedbackDtos.Given(f.getBooking().getId(), studentName(f.getBooking()),
                FeedbackDtos.classTime(f.getBooking()), f.getRatings(), f.getComment(), isEditable(f));
    }

    private static boolean isEditable(ClassFeedback f) {
        return f.getCreatedAt() == null || f.getCreatedAt().plus(EDITABLE_FOR).isAfter(Instant.now());
    }

    private static String studentName(Booking booking) {
        return PersonName.of(booking.getMentee(), "Student");
    }
}
