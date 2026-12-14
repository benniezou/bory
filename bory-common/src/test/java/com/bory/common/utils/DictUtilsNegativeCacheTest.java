package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.TimeUnit;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.core.service.DictDataReadThrough;
import com.bory.common.utils.spring.SpringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

/**
 * P4-040：字典空结果写短 TTL 负缓存防穿透；写缓存失败告警并清除旧值。
 */
class DictUtilsNegativeCacheTest
{
    private static final String DICT_TYPE = "erp_so_status";

    private static final String CACHE_KEY = "sys_dict:" + DICT_TYPE;

    private static final String NIL_KEY = "sys_dict_nil:" + DICT_TYPE;

    private RedisCache redisCache;

    private DictDataReadThrough readThrough;

    private Logger dictLogger;

    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
        redisCache = mock(RedisCache.class);
        readThrough = mock(DictDataReadThrough.class);
        when(beanFactory.getBean(RedisCache.class)).thenReturn(redisCache);
        when(beanFactory.getBean(DictDataReadThrough.class)).thenReturn(readThrough);
        setBeanFactory(beanFactory);

        dictLogger = (Logger) LoggerFactory.getLogger(DictUtils.class);
        appender = new ListAppender<>();
        appender.start();
        dictLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        dictLogger.detachAppender(appender);
        setBeanFactory(null);
    }

    @Test
    void emptyDictWritesNegativeMarkerAndEvictsValue()
    {
        DictUtils.setDictCache(DICT_TYPE, null);

        verify(redisCache).deleteObject(CACHE_KEY);
        verify(redisCache).setCacheObject(NIL_KEY, "1",
                CacheConstants.CACHE_NEGATIVE_TTL_MINUTES, TimeUnit.MINUTES);
    }

    @Test
    void nonEmptyDictClearsNegativeMarkerAndCachesWithFallbackTtl()
    {
        List<SysDictData> datas = List.of(dictData());

        DictUtils.setDictCache(DICT_TYPE, datas);

        verify(redisCache).setCacheObject(CACHE_KEY, datas,
                CacheConstants.CACHE_FALLBACK_TTL_HOURS, TimeUnit.HOURS);
        verify(redisCache).deleteObject(NIL_KEY);
    }

    @Test
    void writeFailureEvictsStaleValueAndLogs()
    {
        List<SysDictData> datas = List.of(dictData());
        doThrow(new RuntimeException("redis down")).when(redisCache)
                .setCacheObject(eq(CACHE_KEY), any(), anyInt(), any());

        assertDoesNotThrow(() -> DictUtils.setDictCache(DICT_TYPE, datas));

        verify(redisCache).deleteObject(CACHE_KEY);
        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.ERROR
                && event.getFormattedMessage().contains("字典缓存写入失败")));
    }

    @Test
    void negativeMarkerWriteFailureIsSwallowed()
    {
        doThrow(new RuntimeException("redis down")).when(redisCache)
                .setCacheObject(eq(NIL_KEY), any(), anyInt(), any());

        assertDoesNotThrow(() -> DictUtils.setDictCache(DICT_TYPE, List.of()));
    }

    @Test
    void isDictNegativeCachedReadsMarkerKey()
    {
        when(redisCache.hasKey(NIL_KEY)).thenReturn(true, false);

        assertTrue(DictUtils.isDictNegativeCached(DICT_TYPE));
        assertFalse(DictUtils.isDictNegativeCached(DICT_TYPE));
    }

    @Test
    void reloadVariantSkipsReadThroughWhenNegativeCached()
    {
        when(redisCache.getCacheObject(CACHE_KEY)).thenReturn(null);
        when(redisCache.hasKey(NIL_KEY)).thenReturn(true);

        assertNull(DictUtils.getDictCacheWithReload(DICT_TYPE));

        verifyNoInteractions(readThrough);
    }

    private static SysDictData dictData()
    {
        SysDictData data = new SysDictData();
        data.setDictLabel("已完成");
        data.setDictValue("3");
        return data;
    }

    private static void setBeanFactory(ConfigurableListableBeanFactory beanFactory) throws Exception
    {
        Field field = SpringUtils.class.getDeclaredField("beanFactory");
        field.setAccessible(true);
        field.set(null, beanFactory);
    }
}
