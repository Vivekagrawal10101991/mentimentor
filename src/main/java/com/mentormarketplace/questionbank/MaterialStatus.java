package com.mentormarketplace.questionbank;

public enum MaterialStatus {
    /** Uploaded. Nothing is sent to the AI until an admin starts it. */
    WAITING,
    QUEUED,
    DONE,
    FAILED
}
