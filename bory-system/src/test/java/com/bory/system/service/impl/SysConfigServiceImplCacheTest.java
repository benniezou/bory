package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.constant.CacheConstants;
import com.bory.common.core.redis.RedisCache;
import com.bory.system.domain.SysConfig;
import com.bory.system.mapper.SysConfigMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * P4-040：未知参数键短 TTL 负缓存；更新缓存刷新延迟到提交后；写缓存失败告警并清除旧值。
 */
class SysConfigServiceImplCacheTest
{
    private SysConfigServiceImpl service;

    private SysConfigMapper configMapper;

    private RedisCache redisCache;

    private Logger serviceLogger;

    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysConfigServiceImpl();
        configMapper = mock(SysConfigMapper.class);
        redisCache = mock(RedisCache.class);
        inject("configMapper", configMapper);
        inject("redisCache", redisCache);

        serviceLogger = (Logger) LoggerFactory.getLogger(SysConfigServiceImpl.class);
        appender = new ListAppender<>();
        appender.start();
        serviceLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown()
    {
        serviceLogger.detachAppender(appender);
        if (TransactionSynchronizationManager.isSynchronizationActive())
        {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysConfigServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private SysConfig config(Long id, String key, String value)
    {
        SysConfig config = new SysConfig();
        config.setConfigId(id);
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setConfigType("N");
        return config;
    }

    @Test
    void unknownConfigKeyIsServedFromNegativeCacheWithoutRepeatQuery()
    {
        when(redisCache.hasKey("sys_config_nil:unknown.key")).thenReturn(false, true);
        when(configMapper.selectConfig(any(SysConfig.class))).thenReturn(null);

        assertEquals("", service.selectConfigByKey("unknown.key"));
        assertEquals("", service.selectConfigByKey("unknown.key"));

        verify(configMapper, times(1)).selectConfig(any(SysConfig.class));
        verify(redisCache).setCacheObject("sys_config_nil:unknown.key", "1",
                CacheConstants.CACHE_NEGATIVE_TTL_MINUTES, TimeUnit.MINUTES);
    }

    @Test
    void knownConfigAfterMissCachesValueAndClearsMarker()
    {
        when(configMapper.selectConfig(any(SysConfig.class))).thenReturn(config(1L, "known.key", "on"));

        assertEquals("on", service.selectConfigByKey("known.key"));

        verify(redisCache).deleteObject("sys_config_nil:known.key");
        verify(redisCache).setCacheObject("sys_config:known.key", "on",
                CacheConstants.CACHE_FALLBACK_TTL_HOURS, TimeUnit.HOURS);
    }

    @Test
    void updateSameKeyWritesCacheOnlyAfterCommit()
    {
        when(configMapper.selectConfigById(1L)).thenReturn(config(1L, "same.key", "old"));
        when(configMapper.updateConfig(any(SysConfig.class))).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();

        assertEquals(1, service.updateConfig(config(1L, "same.key", "new")));

        verify(redisCache, never()).setCacheObject(eq("sys_config:same.key"), any(), anyInt(), any());

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        verify(redisCache).setCacheObject("sys_config:same.key", "new",
                CacheConstants.CACHE_FALLBACK_TTL_HOURS, TimeUnit.HOURS);
    }

    @Test
    void updateCacheFailureEvictsStaleValueAndLogs()
    {
        when(configMapper.selectConfigById(1L)).thenReturn(config(1L, "same.key", "old"));
        when(configMapper.updateConfig(any(SysConfig.class))).thenReturn(1);
        doThrow(new RuntimeException("redis down")).when(redisCache)
                .setCacheObject(eq("sys_config:same.key"), any(), anyInt(), any());

        assertEquals(1, service.updateConfig(config(1L, "same.key", "new")));

        verify(redisCache).deleteObject("sys_config:same.key");
        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.ERROR
                && event.getFormattedMessage().contains("参数配置缓存写入失败")));
    }

    @Test
    void insertCacheFailureKeepsBusinessSuccess()
    {
        when(configMapper.insertConfig(any(SysConfig.class))).thenReturn(1);
        doThrow(new RuntimeException("redis down")).when(redisCache)
                .setCacheObject(eq("sys_config:new.key"), any(), anyInt(), any());

        assertEquals(1, service.insertConfig(config(null, "new.key", "v")));

        verify(redisCache).deleteObject("sys_config:new.key");
        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.ERROR
                && event.getFormattedMessage().contains("参数配置缓存写入失败")));
    }

    @Test
    void negativeCacheWriteFailureDoesNotFailRead()
    {
        when(configMapper.selectConfig(any(SysConfig.class))).thenReturn(null);
        doThrow(new RuntimeException("redis down")).when(redisCache)
                .setCacheObject(eq("sys_config_nil:ghost.key"), any(), anyInt(), any());

        assertEquals("", service.selectConfigByKey("ghost.key"));

        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
                && event.getFormattedMessage().contains("负缓存写入失败")));
    }

    @Test
    void deleteEvictsValueAndNegativeMarkerAfterCommit()
    {
        when(configMapper.selectConfig(any(SysConfig.class))).thenReturn(config(1L, "biz.key", "N"));
        when(configMapper.deleteConfigByIds(any(Long[].class))).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();

        service.deleteConfigByIds(new Long[] { 1L });

        verify(redisCache, never()).deleteObject(any(String.class));

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        verify(redisCache).deleteObject("sys_config:biz.key");
        verify(redisCache).deleteObject("sys_config_nil:biz.key");
    }
}
