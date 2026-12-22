package com.bossai.common.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Redis 实现（生产/联调默认）。依赖 spring-boot-starter-data-redis。
 */
@Component
@ConditionalOnProperty(name = "boss.cache.type", havingValue = "redis", matchIfMissing = true)
public class RedisCacheStore implements CacheStore {

    private final StringRedisTemplate redis;

    public RedisCacheStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void set(String key, String value, long ttlSeconds) {
        redis.opsForValue().set(key, value, Duration.ofSeconds(ttlSeconds));
    }

    @Override
    public String get(String key) {
        return redis.opsForValue().get(key);
    }

    @Override
    public void delete(String key) {
        redis.delete(key);
    }

    @Override
    public boolean exists(String key) {
        return Boolean.TRUE.equals(redis.hasKey(key));
    }

    @Override
    public long increment(String key, long ttlSeconds) {
        Long v = redis.opsForValue().increment(key);
        long result = v == null ? 0L : v;
        if (result == 1L) {
            redis.expire(key, ttlSeconds, java.util.concurrent.TimeUnit.SECONDS);
        }
        return result;
    }
}
