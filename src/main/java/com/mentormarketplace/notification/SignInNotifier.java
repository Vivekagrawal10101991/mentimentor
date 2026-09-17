package com.mentormarketplace.notification;

import com.mentormarketplace.user.model.User;

/** Sends ops alerts when a person signs in. */
public interface SignInNotifier {
    void notifyUserSignedIn(User user);
}
