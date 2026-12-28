package com.bory.framework.aspectj;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.constant.CacheConstants;
import com.bory.common.enums.LimitType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.CacheKeyUtils;

/**
 * N-58：@RateLimiter 切面键内 IP 须以 SHA-256 摘要入键，并保持计数边界与异常语义。
 */
class RateLimiterAspectTest
{
    private static final String CLIENT_IP = "10.0.0.7";

    private static final String OTHER_IP = "10.0.0.8";

    private final StubRedisTemplate redisTemplate = new StubRedisTemplate();

    private final RateLimiterAspect aspect = new RateLimiterAspect();

    RateLimiterAspectTest()
    {
        aspect.setRedisTemplate1(redisTemplate);
    }

    @AfterEach
    void clearRequestContext()
    {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void ipLimitedKeyDigestsClientIpAndKeepsNamespaceAndMethod() throws Throwable
    {
        bindClientIp(CLIENT_IP);
        redisTemplate.result = 1L;

        invoke("ipLimited");

        assertEquals(List.of(expectedIpKey(CLIENT_IP, "ipLimited")), redisTemplate.capturedKeys);
        String key = redisTemplate.capturedKeys.get(0);
        assertTrue(key.startsWith(CacheConstants.RATE_LIMIT_KEY));
        assertFalse(key.contains(CLIENT_IP), "限流键不得包含明文 IP: " + key);
        assertEquals(CacheConstants.RATE_LIMIT_KEY.length() + 64 + 1
                + Target.class.getName().length() + 1 + "ipLimited".length(), key.length());
    }

    @Test
    void differentClientIpsProduceDifferentDigestKeys() throws Throwable
    {
        bindClientIp(CLIENT_IP);
        redisTemplate.result = 1L;
        invoke("ipLimited");
        String firstKey = redisTemplate.capturedKeys.get(0);

        bindClientIp(OTHER_IP);
        invoke("ipLimited");
        String secondKey = redisTemplate.capturedKeys.get(0);

        assertNotEquals(firstKey, secondKey);
        assertEquals(expectedIpKey(OTHER_IP, "ipLimited"), secondKey);
    }

    @Test
    void globalLimitTypeIgnoresClientIpAndKeepsMethodSuffix() throws Throwable
    {
        bindClientIp(CLIENT_IP);
        redisTemplate.result = 1L;

        invoke("globalLimited");

        assertEquals(List.of(CacheConstants.RATE_LIMIT_KEY + Target.class.getName() + "-globalLimited"),
                redisTemplate.capturedKeys);
    }

    @Test
    void requestAtConfiguredCountIsAllowed() throws Throwable
    {
        bindClientIp(CLIENT_IP);
        redisTemplate.result = 3L;

        assertDoesNotThrow(() -> invoke("ipLimited"));
    }

    @Test
    void requestAboveConfiguredCountIsRejected() throws Throwable
    {
        bindClientIp(CLIENT_IP);
        redisTemplate.result = 4L;

        ServiceException ex = assertThrows(ServiceException.class, () -> invoke("ipLimited"));
        assertEquals("访问过于频繁，请稍候再试", ex.getMessage());
    }

    @Test
    void nullScriptResultIsRejected() throws Throwable
    {
        bindClientIp(CLIENT_IP);
        redisTemplate.result = null;

        ServiceException ex = assertThrows(ServiceException.class, () -> invoke("ipLimited"));
        assertEquals("访问过于频繁，请稍候再试", ex.getMessage());
    }

    @Test
    void redisFailureIsWrappedWithGenericMessage() throws Throwable
    {
        bindClientIp(CLIENT_IP);
        redisTemplate.failure = new IllegalStateException("redis down");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> invoke("ipLimited"));
        assertEquals("服务器限流异常，请稍候再试", ex.getMessage());
    }

    private void invoke(String methodName) throws Throwable
    {
        Method method = Arrays.stream(Target.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals(methodName))
                .findFirst().orElseThrow();
        RateLimiter rateLimiter = method.getAnnotation(RateLimiter.class);
        aspect.doBefore(joinPointOf(method), rateLimiter);
    }

    private static JoinPoint joinPointOf(Method method)
    {
        MethodSignature signature = (MethodSignature) Proxy.newProxyInstance(
                MethodSignature.class.getClassLoader(),
                new Class<?>[] { MethodSignature.class },
                (proxy, invoked, args) -> "getMethod".equals(invoked.getName()) ? method : null);
        return (JoinPoint) Proxy.newProxyInstance(
                JoinPoint.class.getClassLoader(),
                new Class<?>[] { JoinPoint.class },
                (proxy, invoked, args) -> "getSignature".equals(invoked.getName()) ? signature : null);
    }

    private static void bindClientIp(String ip)
    {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(ip);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private static String expectedIpKey(String ip, String methodName)
    {
        return CacheConstants.RATE_LIMIT_KEY + CacheKeyUtils.digest(ip) + "-"
                + Target.class.getName() + "-" + methodName;
    }

    private static class Target
    {
        @RateLimiter(time = 60, count = 3, limitType = LimitType.IP)
        public void ipLimited()
        {
        }

        @RateLimiter(time = 60, count = 3)
        public void globalLimited()
        {
        }
    }

    private static class StubRedisTemplate extends RedisTemplate<String, Object>
    {
        private static final long serialVersionUID = 1L;

        Long result = 1L;

        RuntimeException failure;

        List<String> capturedKeys;

        @Override
        @SuppressWarnings("unchecked")
        public <T> T execute(RedisScript<T> script, List<String> keys, Object... args)
        {
            capturedKeys = keys;
            if (failure != null)
            {
                throw failure;
            }
            return (T) result;
        }
    }
}
