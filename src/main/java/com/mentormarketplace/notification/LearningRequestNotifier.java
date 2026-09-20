package com.mentormarketplace.notification;

import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.user.model.User;

/** Ops alerts when a mentee submits learning interest (not on login). */
public interface LearningRequestNotifier {
    void notifyNewLearningRequest(User mentee, LearningRequest request);
}
