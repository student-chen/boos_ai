package com.bossai.common.cache;

public interface CacheStore {

    void set(String key, String value, long ttlSeconds);

    String get(String key);

    void delete(String key);

    boolean exists(String key);

    /**
     * 原子自增，首次创建时设置过期时间，返回自增后的值。
     */
    long increment(String key, long ttlSeconds);
}
