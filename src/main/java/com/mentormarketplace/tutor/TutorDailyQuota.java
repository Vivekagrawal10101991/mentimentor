package com.mentormarketplace.tutor;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Counts questions per student per day, India time. Clearing the chat does not reset it. */
@Component
public class TutorDailyQuota {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final StringRedisTemplate redis;
    private final TutorProperties properties;

    public TutorDailyQuota(StringRedisTemplate redis, TutorProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public int remaining(UUID userId) {
        String used = redis.opsForValue().get(key(userId));
        return Math.max(0, properties.dailyQuestionLimit() - (used == null ? 0 : Integer.parseInt(used)));
    }

    /** Takes one question from today's allowance. Returns the key to give back, or null if none is left. */
    public String take(UUID userId) {
        String key = key(userId);
        Long used = redis.opsForValue().increment(key);
        redis.expire(key, Duration.ofDays(2));
        if (used == null || used > properties.dailyQuestionLimit()) {
            redis.opsForValue().decrement(key);
            return null;
        }
        return key;
    }

    /** For questions that got no answer. */
    public void giveBack(String key) {
        redis.opsForValue().decrement(key);
    }

    private static String key(UUID userId) {
        return "tutor:questions:" + userId + ":" + LocalDate.now(INDIA);
    }
}
