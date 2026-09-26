package com.mentormarketplace.mentor.assessment.model;

public enum AssessmentTerminationReason {
    FULLSCREEN_EXIT,
    TAB_EXIT,
    TIME_EXPIRED,
    NETWORK_RECOVERY_FAILURE,
    USER_CANCELLED,
    /** Attempt abandoned before the quiz UI was entered — does not consume a slot (VOIDED). */
    SETUP_ABANDONED,
    OTHER
}
