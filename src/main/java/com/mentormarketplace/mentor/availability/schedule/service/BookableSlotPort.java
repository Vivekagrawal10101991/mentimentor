package com.mentormarketplace.mentor.availability.schedule.service;

import com.mentormarketplace.mentor.availability.schedule.dto.BookableSlotsData;
import java.time.Instant;
import java.util.UUID;

public interface BookableSlotPort {

    BookableSlotsData listBookableSlots(UUID mentorId, Instant from, Instant to);

    void assertSlotAvailable(UUID mentorId, Instant start, UUID excludeBookingId);
}
