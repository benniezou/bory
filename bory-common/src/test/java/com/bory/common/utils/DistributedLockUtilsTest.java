package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Duration;

import com.bory.common.utils.spring.SpringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/**
 * Redis 分布式锁语义：抢到返回令牌、被占返回 null、Redis 故障 fail-open 哨兵；
 * 释放只删自己的令牌，哨兵/null 直接跳过。
 */
class DistributedLockUtilsTest
{
    private static final String KEY = "bory:test:lock";
    private static final Duration TTL = Duration.ofMinutes(5);
    private static final String UNAVAILABLE = "__lock_unavailable__";

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception
    {
        ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(beanFactory.getBean(StringRedisTemplate.class)).thenReturn(redisTemplate);
        setBeanFactory(beanFactory);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        setBeanFactory(null);
    }

    @Test
    void tryLockReturnsOwnTokenWhenAcquired()
    {
        when(valueOperations.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(true);

        String token = DistributedLockUtils.tryLock(KEY, TTL);

        assertNotNull(token);
        assertEquals(36, token.length());
        verify(valueOperations).setIfAbsent(KEY, token, TTL);
    }

    @Test
    void tryLockReturnsNullWhenKeyHeldElsewhere()
    {
        when(valueOperations.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(false);

        assertNull(DistributedLockUtils.tryLock(KEY, TTL));
    }

    @Test
    void tryLockFailsOpenWhenRedisUnavailable()
    {
        when(valueOperations.setIfAbsent(eq(KEY), anyString(), eq(TTL)))
                .thenThrow(new IllegalStateException("redis down"));

        assertEquals(UNAVAILABLE, DistributedLockUtils.tryLock(KEY, TTL));
    }

    @Test
    void unlockDeletesOwnTokenOnly()
    {
        when(valueOperations.get(KEY)).thenReturn("token-a");

        DistributedLockUtils.unlock(KEY, "token-a");

        verify(redisTemplate).delete(KEY);
    }

    @Test
    void unlockLeavesForeignTokenUntouched()
    {
        when(valueOperations.get(KEY)).thenReturn("token-b");

        DistributedLockUtils.unlock(KEY, "token-a");

        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void unlockSkipsNullTokenAndFailOpenSentinel()
    {
        DistributedLockUtils.unlock(KEY, null);
        DistributedLockUtils.unlock(KEY, UNAVAILABLE);

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void unlockSwallowsRedisFailureAndReliesOnTtl()
    {
        when(valueOperations.get(KEY)).thenThrow(new IllegalStateException("redis down"));

        assertDoesNotThrow(() -> DistributedLockUtils.unlock(KEY, "token-a"));
        verify(redisTemplate, never()).delete(anyString());
    }

    private static void setBeanFactory(ConfigurableListableBeanFactory beanFactory) throws Exception
    {
        Field field = SpringUtils.class.getDeclaredField("beanFactory");
        field.setAccessible(true);
        field.set(null, beanFactory);
    }
}
