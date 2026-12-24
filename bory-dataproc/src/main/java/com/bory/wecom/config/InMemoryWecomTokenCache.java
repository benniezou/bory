package com.bory.wecom.config;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** 有界由调用方 key 空间保证的内存 Token 缓存（单实例或测试用）。 */
public final class InMemoryWecomTokenCache implements WecomTokenCache
{
    private record Entry(String token, Instant expiresAt)
    {
        boolean alive(Instant now)
        {
            return token != null && !token.isBlank() && expiresAt.isAfter(now);
        }

        boolean matches(String used)
        {
            return used != null && used.equals(token);
        }
    }

    private final ConcurrentHashMap<String, Entry> cache = new ConcurrentHashMap<>();

    @Override
    public String get(String key)
    {
        Entry e = cache.get(key);
        if (e == null)
        {
            return null;
        }
        if (!e.alive(Instant.now()))
        {
            cache.remove(key, e);
            return null;
        }
        return e.token();
    }

    @Override
    public void put(String key, String token, Duration ttl)
    {
        cache.put(key, new Entry(token, Instant.now().plus(ttl)));
    }

    @Override
    public boolean invalidateIfMatch(String key, String usedToken)
    {
        AtomicBoolean removed = new AtomicBoolean(false);
        cache.computeIfPresent(key, (k, current) ->
        {
            if (current.matches(usedToken))
            {
                removed.set(true);
                return null;
            }
            return current;
        });
        return removed.get();
    }

    public void clear()
    {
        cache.clear();
    }
}
