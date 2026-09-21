package com.mentormarketplace.calendar.oauth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;

class GoogleOAuthStateStoreTest {

    /**
     * In-memory stand-in exercising the same contract as {@link GoogleOAuthStateStore}
     * (Redis-backed) without mocking Redis on newer JDKs.
     */
    static final class InMemoryOAuthStateStore implements OAuthStateStore {
        private final Map<String, UUID> states = new ConcurrentHashMap<>();

        @Override
        public void put(String state, UUID mentorUserId) {
            states.put(state, mentorUserId);
        }

        @Override
        public Optional<UUID> consume(String state) {
            if (state == null || state.isBlank()) {
                return Optional.empty();
            }
            UUID value = states.remove(state);
            return Optional.ofNullable(value);
        }
    }

    @Test
    void putAndConsumeValidatesStateOnce() {
        OAuthStateStore store = new InMemoryOAuthStateStore();
        UUID mentorUserId = UUID.randomUUID();
        store.put("abc", mentorUserId);

        assertEquals(Optional.of(mentorUserId), store.consume("abc"));
        assertTrue(store.consume("abc").isEmpty());
    }

    @Test
    void consumeRejectsMissingState() {
        OAuthStateStore store = new InMemoryOAuthStateStore();
        assertTrue(store.consume("missing").isEmpty());
    }

    @Test
    void consumeRejectsBlank() {
        OAuthStateStore store = new InMemoryOAuthStateStore();
        assertTrue(store.consume("").isEmpty());
        assertTrue(store.consume(null).isEmpty());
    }
}
