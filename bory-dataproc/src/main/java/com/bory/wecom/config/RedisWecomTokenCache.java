package com.bory.wecom.config;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;

import com.bory.common.core.redis.RedisCache;

/**
 * 基于现有 {@link RedisCache} 的集群共享 Token 缓存。
 *
 * <p>RedisTemplate 的值序列化是 FastJson2JsonRedisSerializer(Object.class)，因此只存纯字符串，
 * 避免记录类型在反序列化时的类型信息问题。条件失效是「读回比对 + delete」，
 * 跨实例极端并发下可能多刷新一次 gettoken（仍在频率阈值内），不会产生脏 token。
 *
 * @author bory
 */
@Component
public class RedisWecomTokenCache implements WecomTokenCache
{
    private final RedisCache redisCache;

    public RedisWecomTokenCache(RedisCache redisCache)
    {
        this.redisCache = redisCache;
    }

    @Override
    public String get(String key)
    {
        Object value = redisCache.getCacheObject(key);
        return value instanceof String s && !s.isBlank() ? s : null;
    }

    @Override
    public void put(String key, String token, Duration ttl)
    {
        redisCache.setCacheObject(key, token, Math.max(1, (int) ttl.getSeconds()), TimeUnit.SECONDS);
    }

    @Override
    public boolean invalidateIfMatch(String key, String usedToken)
    {
        if (usedToken == null)
        {
            return redisCache.deleteObject(key);
        }
        String current = get(key);
        if (!usedToken.equals(current))
        {
            return false;
        }
        return redisCache.deleteObject(key);
    }
}
