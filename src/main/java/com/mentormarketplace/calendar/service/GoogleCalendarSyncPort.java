package com.mentormarketplace.calendar.service;

import com.mentormarketplace.booking.model.Booking;
import java.util.UUID;

public interface GoogleCalendarSyncPort {

    Booking syncBooking(UUID bookingId);

    Booking syncBooking(Booking booking);

    Booking updateEventForReschedule(Booking booking);

    void cancelCalendarEvent(Booking booking);
}
