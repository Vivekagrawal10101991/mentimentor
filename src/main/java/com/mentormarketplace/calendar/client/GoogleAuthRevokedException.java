package com.mentormarketplace.calendar.client;

/**
 * Thrown when Google returns 401/403 indicating revoked or expired Calendar authorization.
 */
public class GoogleAuthRevokedException extends RuntimeException {

    public GoogleAuthRevokedException(String message) {
        super(message);
    }
}
