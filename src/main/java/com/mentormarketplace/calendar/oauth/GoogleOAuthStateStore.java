package com.mentormarketplace.calendar.oauth;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Stores OAuth {@code state} → mentor user id mapping for CSRF protection.
 */
@Service
public class GoogleOAuthStateStore implements OAuthStateStore {

    private static final String PREFIX = "oauth:gcal:state:";
    private static final Duration TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate stringRedisTemplate;

    public GoogleOAuthStateStore(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public void put(String state, UUID mentorUserId) {
        stringRedisTemplate.opsForValue().set(PREFIX + state, mentorUserId.toString(), TTL);
    }

    /**
     * Consumes the state (one-time use). Returns empty if missing/expired/invalid.
     */
    public Optional<UUID> consume(String state) {
        if (state == null || state.isBlank()) {
            return Optional.empty();
        }
        String key = PREFIX + state;
        String value = stringRedisTemplate.opsForValue().get(key);
        if (value == null) {
            return Optional.empty();
        }
        stringRedisTemplate.delete(key);
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
