package com.liudashi.liudashi_agent.agent;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

/**
 * 长期记忆写入 Redis List（按 userId），超出条数时丢弃最旧；每次写入刷新 TTL。
 */
public final class RedisLongTermFactStore implements LongTermFactStore {

    /** Redis List 键前缀，与 {@code liudashi:ltm:{memoryKey}} 一致；供调试工具 SCAN 使用 */
    public static final String MEMORY_LIST_KEY_PREFIX = "liudashi:ltm:";

    private static final String KEY_PREFIX = MEMORY_LIST_KEY_PREFIX;

    private final StringRedisTemplate redis;
    private final int maxFactsPerUser;
    private final int ttlDays;

    public RedisLongTermFactStore(StringRedisTemplate redis, int maxFactsPerUser, int ttlDays) {
        this.redis = redis;
        this.maxFactsPerUser = maxFactsPerUser;
        this.ttlDays = ttlDays;
    }

    @Override
    public void addFact(String userId, String factLine) {
        if (userId == null || userId.isBlank() || factLine == null || factLine.isBlank()) {
            return;
        }
        String key = key(userId.strip());
        String line = factLine.strip();
        redis.opsForList().rightPush(key, line);
        Long len = redis.opsForList().size(key);
        if (len != null && len > maxFactsPerUser) {
            redis.opsForList().trim(key, -maxFactsPerUser, -1);
        }
        redis.expire(key, Duration.ofDays(ttlDays));
    }

    @Override
    public List<String> factsForPrompt(String userId) {
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        String key = key(userId.strip());
        List<String> range = redis.opsForList().range(key, 0, -1);
        if (range == null || range.isEmpty()) {
            return List.of();
        }
        return Collections.unmodifiableList(range);
    }

    @Override
    public void clearUser(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        redis.delete(key(userId.strip()));
    }

    private static String key(String userId) {
        return KEY_PREFIX + safeKeyPart(userId);
    }

    private static String safeKeyPart(String userId) {
        String s = userId.strip();
        if (s.length() > 160) {
            s = s.substring(0, 160);
        }
        return s.replace(':', '_').replace('\n', '_').replace('\r', '_');
    }
}
