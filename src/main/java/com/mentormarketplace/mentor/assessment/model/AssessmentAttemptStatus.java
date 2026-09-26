package com.mentormarketplace.mentor.assessment.model;

/**
 * Lifecycle of a mentor assessment attempt.
 * ACTIVE / SUBMITTED / TERMINATED / EXPIRED consume an attempt slot.
 * VOIDED means setup never completed (quiz never entered) and does not consume a slot.
 */
public enum AssessmentAttemptStatus {
    ACTIVE,
    SUBMITTED,
    TERMINATED,
    EXPIRED,
    VOIDED
}
