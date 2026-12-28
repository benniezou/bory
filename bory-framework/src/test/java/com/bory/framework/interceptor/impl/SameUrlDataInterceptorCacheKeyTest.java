package com.bory.framework.interceptor.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.constant.CacheConstants;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.utils.CacheKeyUtils;

/**
 * N-58：防重复提交缓存键须以请求身份（方法/地址/查询串/令牌）摘要入键，不泄漏明文。
 */
class SameUrlDataInterceptorCacheKeyTest
{
    private static final String TOKEN_HEADER = "Authorization";

    private static final String TOKEN = "Bearer secret-token";

    private final StubRedisCache redisCache = new StubRedisCache();

    private final SameUrlDataInterceptor interceptor = new SameUrlDataInterceptor();

    @BeforeEach
    void setUp()
    {
        ReflectionTestUtils.setField(interceptor, "redisCache", redisCache);
        ReflectionTestUtils.setField(interceptor, "header", TOKEN_HEADER);
    }

    @Test
    void cacheKeyDigestsRequestIdentityWithoutPlaintext()
    {
        MockHttpServletRequest request = request("POST", "/system/user/export", "a=1", "a", "1", TOKEN);

        assertFalse(interceptor.isRepeatSubmit(request, 5000));

        String expectedIdentity = "POST:/system/user/export?a=1\n" + TOKEN;
        String expectedKey = CacheConstants.REPEAT_SUBMIT_KEY + CacheKeyUtils.digest(expectedIdentity);
        assertEquals(List.of(expectedKey), new ArrayList<>(redisCache.store.keySet()));
        assertEquals(CacheConstants.REPEAT_SUBMIT_KEY.length() + 64, expectedKey.length());
        assertFalse(expectedKey.contains("/system/user/export"));
        assertFalse(expectedKey.contains("a=1"));
        assertFalse(expectedKey.contains("secret-token"));
        assertFalse(expectedKey.contains("Bearer"));
    }

    @Test
    void sameRequestSameTokenWithinIntervalIsRepeat()
    {
        MockHttpServletRequest request = request("POST", "/system/user/export", null, null, null, TOKEN);

        assertFalse(interceptor.isRepeatSubmit(request, 5000));
        assertTrue(interceptor.isRepeatSubmit(request, 5000));
    }

    @Test
    void sameRequestWithDifferentTokenGetsSeparateWindow()
    {
        MockHttpServletRequest first = request("POST", "/system/user/submit", "x=1", "x", "1", "Bearer token-a");
        MockHttpServletRequest second = request("POST", "/system/user/submit", "x=1", "x", "1", "Bearer token-b");

        assertFalse(interceptor.isRepeatSubmit(first, 5000));
        assertFalse(interceptor.isRepeatSubmit(second, 5000));
        assertEquals(2, redisCache.store.size());
    }

    @Test
    void sameIdentityDifferentParamsIsNotRepeat()
    {
        MockHttpServletRequest first = request("POST", "/system/user/submit", null, "a", "1", TOKEN);
        MockHttpServletRequest second = request("POST", "/system/user/submit", null, "b", "2", TOKEN);

        assertFalse(interceptor.isRepeatSubmit(first, 5000));
        assertFalse(interceptor.isRepeatSubmit(second, 5000));
        assertEquals(1, redisCache.store.size());
    }

    @Test
    void missingTokenStillDigestsRequestKey()
    {
        MockHttpServletRequest request = request("PUT", "/system/config", "k=v", "k", "v", null);

        assertFalse(interceptor.isRepeatSubmit(request, 5000));

        String expectedKey = CacheConstants.REPEAT_SUBMIT_KEY
                + CacheKeyUtils.digest("PUT:/system/config?k=v\n");
        assertTrue(redisCache.store.containsKey(expectedKey));
    }

    @Test
    void multipartRequestBypassesCacheKey()
    {
        MockHttpServletRequest request = request("POST", "/system/file/upload", null, null, null, TOKEN);
        request.setContentType("multipart/form-data; boundary=abc");

        assertFalse(interceptor.isRepeatSubmit(request, 5000));
        assertTrue(redisCache.store.isEmpty());
    }

    private static MockHttpServletRequest request(String method, String uri, String queryString,
            String paramName, String paramValue, String token)
    {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        if (queryString != null)
        {
            request.setQueryString(queryString);
        }
        if (paramName != null)
        {
            request.addParameter(paramName, paramValue);
        }
        if (token != null)
        {
            request.addHeader(TOKEN_HEADER, token);
        }
        return request;
    }

    private static class StubRedisCache extends RedisCache
    {
        final Map<String, Object> store = new HashMap<>();

        @Override
        @SuppressWarnings("unchecked")
        public <T> T getCacheObject(String key)
        {
            return (T) store.get(key);
        }

        @Override
        public <T> void setCacheObject(String key, T value, Integer timeout, TimeUnit timeUnit)
        {
            store.put(key, value);
        }
    }
}
