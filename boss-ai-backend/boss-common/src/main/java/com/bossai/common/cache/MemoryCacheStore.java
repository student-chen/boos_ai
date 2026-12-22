package com.bossai.common.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 本地内存实现，仅用于无 Redis 的本地开发（boss.cache.type=memory）。生产必须使用 redis。
 */
@Component
@ConditionalOnProperty(name = "boss.cache.type", havingValue = "memory")
public class MemoryCacheStore implements CacheStore {

    private static final class Entry {
        final String value;
        final long expireAt;
        final AtomicLong counter;

        Entry(String value, long expireAt) {
            this.value = value;
            this.expireAt = expireAt;
            this.counter = new AtomicLong(parseLongSafe(value));
        }
    }

    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    @Override
    public void set(String key, String value, long ttlSeconds) {
        store.put(key, new Entry(value, expireAt(ttlSeconds)));
    }

    @Override
    public String get(String key) {
        Entry e = store.get(key);
        if (e == null) {
            return null;
        }
        if (System.currentTimeMillis() > e.expireAt) {
            store.remove(key, e);
            return null;
        }
        return e.counter != null && e.value == null ? String.valueOf(e.counter.get()) : e.value;
    }

    @Override
    public void delete(String key) {
        store.remove(key);
    }

    @Override
    public boolean exists(String key) {
        return get(key) != null;
    }

    @Override
    public long increment(String key, long ttlSeconds) {
        long now = System.currentTimeMillis();
        Entry e = store.compute(key, (k, old) -> {
            if (old == null || now > old.expireAt) {
                Entry fresh = new Entry(null, expireAt(ttlSeconds));
                fresh.counter.set(0);
                return fresh;
            }
            return old;
        });
        return e.counter.incrementAndGet();
    }

    private static long expireAt(long ttlSeconds) {
        return System.currentTimeMillis() + ttlSeconds * 1000L;
    }

    private static long parseLongSafe(String s) {
        if (s == null) {
            return 0L;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
