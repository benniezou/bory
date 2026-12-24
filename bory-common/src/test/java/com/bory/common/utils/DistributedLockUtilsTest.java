package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.utils.spring.SpringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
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
    private Logger lockLogger;
    private ListAppender<ILoggingEvent> appender;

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
        lockLogger = (Logger) LoggerFactory.getLogger(DistributedLockUtils.class);
        appender = new ListAppender<>();
        appender.start();
        lockLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        lockLogger.detachAppender(appender);
        appender.stop();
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
        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
                && event.getFormattedMessage().contains(KEY)
                && event.getThrowableProxy() != null
                && event.getThrowableProxy().getClassName().equals(IllegalStateException.class.getName())));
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
        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
                && event.getFormattedMessage().contains(KEY)
                && event.getThrowableProxy() != null
                && event.getThrowableProxy().getClassName().equals(IllegalStateException.class.getName())));
    }

    private static void setBeanFactory(ConfigurableListableBeanFactory beanFactory) throws Exception
    {
        Field field = SpringUtils.class.getDeclaredField("beanFactory");
        field.setAccessible(true);
        field.set(null, beanFactory);
    }
}
