package com.mentormarketplace.notification;

import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.user.model.User;

/** Sends ops alerts when mentees submit learning interest. */
public interface LearningRequestNotifier {
    void notifyNewLearningRequest(User mentee, LearningRequest request);
}
