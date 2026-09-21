package com.mentormarketplace.booking.meeting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.BookingType;
import com.mentormarketplace.config.SessionProperties;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionJoinWindowCalculatorTest {

    private SessionJoinWindowCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new SessionJoinWindowCalculator(new SessionProperties(10, 30, 60));
    }

    @Test
    void tooEarlyBeforeWindow() {
        Booking booking = bookingAt(Instant.parse("2026-09-21T12:00:00Z"));
        Instant now = Instant.parse("2026-09-21T11:40:00Z");
        SessionJoinWindowCalculator.JoinWindow window = calculator.compute(booking, now);
        assertFalse(window.canJoinByTime());
        assertEquals("too_early", window.reason());
    }

    @Test
    void openTenMinutesBefore() {
        Booking booking = bookingAt(Instant.parse("2026-09-21T12:00:00Z"));
        Instant now = Instant.parse("2026-09-21T11:50:00Z");
        SessionJoinWindowCalculator.JoinWindow window = calculator.compute(booking, now);
        assertTrue(window.canJoinByTime());
        assertEquals("open", window.reason());
    }

    @Test
    void openDuringSession() {
        Booking booking = bookingAt(Instant.parse("2026-09-21T12:00:00Z"));
        Instant now = Instant.parse("2026-09-21T12:30:00Z");
        SessionJoinWindowCalculator.JoinWindow window = calculator.compute(booking, now);
        assertTrue(window.canJoinByTime());
    }

    @Test
    void openShortlyAfterScheduledEnd() {
        Booking booking = bookingAt(Instant.parse("2026-09-21T12:00:00Z"));
        // Default duration 60m → end 13:00; late window +30m → closes 13:30
        Instant now = Instant.parse("2026-09-21T13:20:00Z");
        SessionJoinWindowCalculator.JoinWindow window = calculator.compute(booking, now);
        assertTrue(window.canJoinByTime());
    }

    @Test
    void tooLateAfterGrace() {
        Booking booking = bookingAt(Instant.parse("2026-09-21T12:00:00Z"));
        Instant now = Instant.parse("2026-09-21T13:31:00Z");
        SessionJoinWindowCalculator.JoinWindow window = calculator.compute(booking, now);
        assertFalse(window.canJoinByTime());
        assertEquals("too_late", window.reason());
    }

    @Test
    void durationDefaultsToSixtyMinutes() {
        Booking booking = bookingAt(Instant.parse("2026-09-21T12:00:00Z"));
        SessionJoinWindowCalculator.JoinWindow window =
                calculator.compute(booking, Instant.parse("2026-09-21T12:00:00Z"));
        assertEquals(60, window.durationMinutes());
        assertEquals(
                Instant.parse("2026-09-21T12:00:00Z").plus(60, ChronoUnit.MINUTES),
                window.scheduledEnd()
        );
    }

    private static Booking bookingAt(Instant scheduled) {
        User mentee = new User();
        User mentorUser = new User();
        Mentor mentor = new Mentor();
        mentor.setUser(mentorUser);

        Booking booking = new Booking();
        booking.setMentee(mentee);
        booking.setMentor(mentor);
        booking.setType(BookingType.SCHEDULED);
        booking.setStatus(BookingStatus.confirmed);
        booking.setScheduledTime(scheduled);
        return booking;
    }
}
