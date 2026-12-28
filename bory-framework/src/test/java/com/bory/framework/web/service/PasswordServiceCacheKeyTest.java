package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.user.UserPasswordNotMatchException;
import com.bory.common.exception.user.UserPasswordRetryLimitExceedException;
import com.bory.common.utils.CacheKeyUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.framework.security.context.AuthenticationContextHolder;

/**
 * N-58：登录失败计数缓存键须以用户名摘要入键，读写删口径一致且不泄漏明文用户名。
 */
class PasswordServiceCacheKeyTest
{
    private static final String USERNAME = "alice";

    private final StubRedisCache redisCache = new StubRedisCache();

    private final StubPasswordService service = new StubPasswordService();

    @BeforeAll
    static void initSpringUtils()
    {
        GenericApplicationContext context = new GenericApplicationContext();
        StaticMessageSource messageSource = new StaticMessageSource();
        messageSource.setUseCodeAsDefaultMessage(true);
        context.getBeanFactory().registerSingleton("messageSource", messageSource);
        new SpringUtils().postProcessBeanFactory(context.getBeanFactory());
    }

    PasswordServiceCacheKeyTest()
    {
        ReflectionTestUtils.setField(service, "redisCache", redisCache);
        ReflectionTestUtils.setField(service, "maxRetryCount", 5);
        ReflectionTestUtils.setField(service, "lockTime", 10);
    }

    @AfterEach
    void clearContext()
    {
        AuthenticationContextHolder.clearContext();
    }

    @Test
    void failedPasswordWritesDigestKeyWithoutPlaintextUsername()
    {
        service.matched = false;
        AuthenticationContextHolder.setContext(new UsernamePasswordAuthenticationToken(USERNAME, "wrong-pass"));

        assertThrows(UserPasswordNotMatchException.class, () -> service.validate(new User()));

        String expectedKey = CacheConstants.PWD_ERR_CNT_KEY + CacheKeyUtils.digest(USERNAME);
        assertEquals(List.of(expectedKey), redisCache.readKeys);
        assertEquals(List.of(expectedKey), redisCache.writeKeys);
        assertEquals(1, redisCache.store.get(expectedKey));
        assertFalse(expectedKey.contains(USERNAME));
        assertFalse(redisCache.store.containsKey(CacheConstants.PWD_ERR_CNT_KEY + USERNAME));
    }

    @Test
    void incrementContinuesFromDigestKeyedRetryCount()
    {
        service.matched = false;
        String expectedKey = CacheConstants.PWD_ERR_CNT_KEY + CacheKeyUtils.digest(USERNAME);
        redisCache.store.put(expectedKey, 2);
        AuthenticationContextHolder.setContext(new UsernamePasswordAuthenticationToken(USERNAME, "wrong-pass"));

        assertThrows(UserPasswordNotMatchException.class, () -> service.validate(new User()));

        assertEquals(3, redisCache.store.get(expectedKey));
        assertEquals(List.of(expectedKey), redisCache.writeKeys);
    }

    @Test
    void retryLimitIsReadFromDigestKeyOnly()
    {
        service.matched = false;
        String digestKey = CacheConstants.PWD_ERR_CNT_KEY + CacheKeyUtils.digest(USERNAME);
        redisCache.store.put(digestKey, 5);
        redisCache.store.put(CacheConstants.PWD_ERR_CNT_KEY + USERNAME, 0);
        AuthenticationContextHolder.setContext(new UsernamePasswordAuthenticationToken(USERNAME, "wrong-pass"));

        assertThrows(UserPasswordRetryLimitExceedException.class, () -> service.validate(new User()));

        assertEquals(List.of(digestKey), redisCache.readKeys);
        assertTrue(redisCache.writeKeys.isEmpty());
    }

    @Test
    void plaintextLegacyKeyDoesNotTriggerLock()
    {
        service.matched = false;
        String digestKey = CacheConstants.PWD_ERR_CNT_KEY + CacheKeyUtils.digest(USERNAME);
        redisCache.store.put(CacheConstants.PWD_ERR_CNT_KEY + USERNAME, 5);
        AuthenticationContextHolder.setContext(new UsernamePasswordAuthenticationToken(USERNAME, "wrong-pass"));

        assertThrows(UserPasswordNotMatchException.class, () -> service.validate(new User()));

        assertEquals(1, redisCache.store.get(digestKey));
        assertEquals(5, redisCache.store.get(CacheConstants.PWD_ERR_CNT_KEY + USERNAME));
    }

    @Test
    void successfulLoginClearsDigestKey()
    {
        service.matched = true;
        String digestKey = CacheConstants.PWD_ERR_CNT_KEY + CacheKeyUtils.digest(USERNAME);
        redisCache.store.put(digestKey, 2);
        AuthenticationContextHolder.setContext(new UsernamePasswordAuthenticationToken(USERNAME, "right-pass"));

        assertDoesNotThrow(() -> service.validate(new User()));

        assertFalse(redisCache.store.containsKey(digestKey));
        assertEquals(List.of(digestKey), redisCache.deleteKeys);
    }

    @Test
    void clearLoginRecordCacheDeletesDigestKey()
    {
        String digestKey = CacheConstants.PWD_ERR_CNT_KEY + CacheKeyUtils.digest(USERNAME);
        redisCache.store.put(digestKey, 2);

        service.clearLoginRecordCache(USERNAME);

        assertFalse(redisCache.store.containsKey(digestKey));
        assertEquals(List.of(digestKey), redisCache.deleteKeys);
    }

    private static class StubPasswordService extends PasswordService
    {
        boolean matched;

        @Override
        public boolean matches(User user, String rawPassword)
        {
            return matched;
        }
    }

    private static class StubRedisCache extends RedisCache
    {
        final Map<String, Object> store = new HashMap<>();

        final List<String> readKeys = new ArrayList<>();

        final List<String> writeKeys = new ArrayList<>();

        final List<String> deleteKeys = new ArrayList<>();

        @Override
        @SuppressWarnings("unchecked")
        public <T> T getCacheObject(String key)
        {
            readKeys.add(key);
            return (T) store.get(key);
        }

        @Override
        public <T> void setCacheObject(String key, T value, Integer timeout, TimeUnit timeUnit)
        {
            writeKeys.add(key);
            store.put(key, value);
        }

        @Override
        public Boolean hasKey(String key)
        {
            return store.containsKey(key);
        }

        @Override
        public boolean deleteObject(String key)
        {
            deleteKeys.add(key);
            return store.remove(key) != null;
        }
    }
}
