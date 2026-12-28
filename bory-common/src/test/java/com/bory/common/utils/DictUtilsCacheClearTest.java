package com.bory.common.utils;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.common.constant.CacheConstants;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.utils.spring.SpringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

/**
 * N-52：清空字典缓存必须走 SCAN 遍历，不得对大键空间发 KEYS。
 */
class DictUtilsCacheClearTest
{
    private RedisCache redisCache;

    @BeforeEach
    void setUp() throws Exception
    {
        ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
        redisCache = mock(RedisCache.class);
        when(beanFactory.getBean(RedisCache.class)).thenReturn(redisCache);
        setBeanFactory(beanFactory);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        setBeanFactory(null);
    }

    @Test
    void clearDictCacheScansBothNamespacesAndDeletesScannedKeys()
    {
        List<String> dictKeys = List.of("sys_dict:a", "sys_dict:b");
        List<String> nilKeys = List.of("sys_dict_nil:x");
        when(redisCache.scanKeys(CacheConstants.SYS_DICT_KEY + "*")).thenReturn(dictKeys);
        when(redisCache.scanKeys(CacheConstants.SYS_DICT_NIL_KEY + "*")).thenReturn(nilKeys);

        DictUtils.clearDictCache();

        verify(redisCache).scanKeys(CacheConstants.SYS_DICT_KEY + "*");
        verify(redisCache).scanKeys(CacheConstants.SYS_DICT_NIL_KEY + "*");
        verify(redisCache).deleteObject(dictKeys);
        verify(redisCache).deleteObject(nilKeys);
    }

    private static void setBeanFactory(ConfigurableListableBeanFactory beanFactory) throws Exception
    {
        Field field = SpringUtils.class.getDeclaredField("beanFactory");
        field.setAccessible(true);
        field.set(null, beanFactory);
    }
}
