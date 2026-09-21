package com.mentormarketplace.calendar.oauth;

import java.util.Optional;
import java.util.UUID;

public interface OAuthStateStore {

    void put(String state, UUID mentorUserId);

    Optional<UUID> consume(String state);
}
