package com.bory.common.utils;

import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import com.bory.common.utils.spring.SpringUtils;

/**
 * Redis 分布式锁工具（setIfAbsent + 令牌校验释放）。
 *
 * @author bory
 */
public class DistributedLockUtils
{
    private static final Logger log = LoggerFactory.getLogger(DistributedLockUtils.class);

    /** Redis 故障时返回该哨兵令牌，调用方按无锁继续：宁可重复执行，也不能让调度整体停摆 */
    private static final String UNAVAILABLE_TOKEN = "__lock_unavailable__";

    private DistributedLockUtils()
    {
    }

    /**
     * 尝试加锁。成功返回令牌，已被占用返回 null；Redis 故障返回哨兵令牌（按无锁执行）。
     */
    public static String tryLock(String key, Duration ttl)
    {
        try
        {
            String token = UUID.randomUUID().toString();
            Boolean acquired = template().opsForValue().setIfAbsent(key, token, ttl);
            return Boolean.TRUE.equals(acquired) ? token : null;
        }
        catch (Exception e)
        {
            log.warn("获取分布式锁失败，按无锁继续: key={}, err={}", key, e.getMessage());
            return UNAVAILABLE_TOKEN;
        }
    }

    /**
     * 释放锁：只删除自己持有（令牌一致）的锁。
     */
    public static void unlock(String key, String token)
    {
        if (token == null || UNAVAILABLE_TOKEN.equals(token))
        {
            return;
        }
        try
        {
            StringRedisTemplate template = template();
            if (token.equals(template.opsForValue().get(key)))
            {
                template.delete(key);
            }
        }
        catch (Exception e)
        {
            log.warn("释放分布式锁失败（由 TTL 兜底）: key={}, err={}", key, e.getMessage());
        }
    }

    private static StringRedisTemplate template()
    {
        return SpringUtils.getBean(StringRedisTemplate.class);
    }
}
