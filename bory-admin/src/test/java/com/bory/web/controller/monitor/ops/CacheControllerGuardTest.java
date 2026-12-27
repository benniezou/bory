package com.bory.web.controller.monitor.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.redis.RedisCache;
import com.bory.system.domain.Cache;

/**
 * P4-039：缓存管理面必须 SCAN 遍历、按已知命名空间白名单读写，clearAll 需二次确认。
 */
class CacheControllerGuardTest
{
    private RedisCache redisCache;
    private CacheController controller;

    @BeforeEach
    void setUp()
    {
        redisCache = mock(RedisCache.class);
        controller = new CacheController();
        ReflectionTestUtils.setField(controller, "redisCache", redisCache);
    }

    @Test
    @DisplayName("未知缓存名称拒绝列举且不访问 Redis")
    void getKeysRejectsUnmanagedCacheName()
    {
        AjaxResult result = controller.getCacheKeys("sys_user:");

        assertTrue(result.isError());
        verify(redisCache, never()).scanKeys(anyString());
    }

    @Test
    @DisplayName("列举缓存键使用 SCAN 且限定命名空间")
    void getKeysUsesScanWithinManagedNamespace()
    {
        when(redisCache.scanKeys(CacheConstants.LOGIN_TOKEN_KEY + "*"))
                .thenReturn(List.of("login_tokens:a", "login_tokens:b"));

        AjaxResult result = controller.getCacheKeys(CacheConstants.LOGIN_TOKEN_KEY);

        assertTrue(result.isSuccess());
        Collection<String> data = (Collection<String>) result.get(AjaxResult.DATA_TAG);
        assertEquals(List.of("login_tokens:a", "login_tokens:b"), new ArrayList<>(data));
    }

    @Test
    @DisplayName("读取缓存值拒绝跨命名空间键")
    void getValueRejectsKeyOutsideNamespace()
    {
        AjaxResult result = controller.getCacheValue(CacheConstants.LOGIN_TOKEN_KEY, "sys_user:1");

        assertTrue(result.isError());
        verify(redisCache, never()).getCacheObject(anyString());
    }

    @Test
    @DisplayName("读取缓存值对白名单命名空间放行")
    void getValueReadsWhitelistedKey()
    {
        when(redisCache.getCacheObject("login_tokens:abc")).thenReturn("value-1");

        AjaxResult result = controller.getCacheValue(CacheConstants.LOGIN_TOKEN_KEY, "login_tokens:abc");

        assertTrue(result.isSuccess());
        Cache cache = (Cache) result.get(AjaxResult.DATA_TAG);
        assertEquals("value-1", cache.getCacheValue());
    }

    @Test
    @DisplayName("读取非字符串缓存对象安全转为展示字符串，不抛 ClassCastException")
    void getValueConvertsNonStringObjectsSafely()
    {
        when(redisCache.getCacheObject("login_tokens:42")).thenReturn(42);
        AjaxResult integerResult = controller.getCacheValue(CacheConstants.LOGIN_TOKEN_KEY, "login_tokens:42");

        assertTrue(integerResult.isSuccess());
        Cache integerCache = (Cache) integerResult.get(AjaxResult.DATA_TAG);
        assertEquals("42", integerCache.getCacheValue());

        when(redisCache.getCacheObject("login_tokens:map")).thenReturn(Map.of("k", "v"));
        AjaxResult mapResult = controller.getCacheValue(CacheConstants.LOGIN_TOKEN_KEY, "login_tokens:map");

        assertTrue(mapResult.isSuccess());
        Cache mapCache = (Cache) mapResult.get(AjaxResult.DATA_TAG);
        assertEquals("{k=v}", mapCache.getCacheValue());
    }

    @Test
    @DisplayName("读取空缓存值保留 null，不误转字符串")
    void getValueKeepsNullValue()
    {
        when(redisCache.getCacheObject("login_tokens:missing")).thenReturn(null);

        AjaxResult result = controller.getCacheValue(CacheConstants.LOGIN_TOKEN_KEY, "login_tokens:missing");

        assertTrue(result.isSuccess());
        Cache cache = (Cache) result.get(AjaxResult.DATA_TAG);
        assertNull(cache.getCacheValue());
    }

    @Test
    @DisplayName("按名称清理拒绝未知命名空间")
    void clearCacheNameRejectsUnmanagedName()
    {
        AjaxResult result = controller.clearCacheName("sys_user:");

        assertTrue(result.isError());
        verify(redisCache, never()).scanKeys(anyString());
        verify(redisCache, never()).deleteObject(any(Collection.class));
    }

    @Test
    @DisplayName("按键清理拒绝非白名单键")
    void clearCacheKeyRejectsUnmanagedKey()
    {
        AjaxResult result = controller.clearCacheKey("sys_user:1");

        assertTrue(result.isError());
        verify(redisCache, never()).deleteObject(anyString());
    }

    @Test
    @DisplayName("按键清理对白名单键放行")
    void clearCacheKeyDeletesManagedKey()
    {
        String key = CacheConstants.SYS_CONFIG_KEY + "sys.index.skinName";

        AjaxResult result = controller.clearCacheKey(key);

        assertTrue(result.isSuccess());
        verify(redisCache).deleteObject(key);
    }

    @Test
    @DisplayName("清空全部缓存必须二次确认，确认后使用 SCAN")
    void clearCacheAllRequiresConfirmation()
    {
        AjaxResult rejected = controller.clearCacheAll(false);

        assertTrue(rejected.isError());
        verify(redisCache, never()).scanKeys("*");
        verify(redisCache, never()).deleteObject(any(Collection.class));

        when(redisCache.scanKeys("*")).thenReturn(List.of("a", "b"));
        AjaxResult confirmed = controller.clearCacheAll(true);

        assertTrue(confirmed.isSuccess());
        verify(redisCache).deleteObject(List.of("a", "b"));
    }
}
