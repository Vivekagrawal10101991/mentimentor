package com.mentormarketplace.booking.model;

/**
 * Live meeting infrastructure used for an online class.
 * MVP: mentors supply a Google Meet URL manually.
 * Future: automated providers (e.g. Google Calendar/Meet API) can be added
 * without changing the booking ownership / session lifecycle model.
 */
public enum MeetingProvider {
    GOOGLE_MEET
}
