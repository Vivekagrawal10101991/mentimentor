package com.mentormarketplace.tutor;

public class TutorUnavailableException extends RuntimeException {

    public TutorUnavailableException(String message) {
        super(message);
    }

    public TutorUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
