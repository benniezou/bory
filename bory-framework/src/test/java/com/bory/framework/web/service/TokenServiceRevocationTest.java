package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.constant.CacheConstants;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.redis.RedisCache;

/**
 * S714-001：按 userId 吊销会话。只删目标用户的会话，保留其他用户与当前会话；Redis 故障必须向上抛出。
 */
class TokenServiceRevocationTest
{
    private final FakeRedisCache redisCache = new FakeRedisCache();

    private final TokenService tokenService = newTokenService();

    @Test
    void revokesOnlyTargetUserSessions()
    {
        redisCache.put("a", 1L);
        redisCache.put("b", 1L);
        redisCache.put("c", 2L);

        int revoked = tokenService.delLoginUserByUserId(1L);

        assertEquals(2, revoked);
        assertEquals(List.of(key("a"), key("b")), redisCache.deleted);
        assertTrue(redisCache.sessions.containsKey(key("c")));
    }

    @Test
    void keepsCurrentSessionWhenTokenExcluded()
    {
        redisCache.put("current", 1L);
        redisCache.put("other", 1L);

        int revoked = tokenService.delLoginUserByUserId(1L, "current");

        assertEquals(1, revoked);
        assertEquals(List.of(key("other")), redisCache.deleted);
        assertTrue(redisCache.sessions.containsKey(key("current")));
    }

    @Test
    void returnsZeroWhenNoSessionBelongsToUser()
    {
        redisCache.put("c", 2L);

        assertEquals(0, tokenService.delLoginUserByUserId(1L));
        assertTrue(redisCache.deleted.isEmpty());
        assertEquals(1, redisCache.sessions.size());
    }

    @Test
    void skipsKeyWhoseSessionAlreadyExpired()
    {
        redisCache.sessions.put(key("ghost"), null);

        assertEquals(0, tokenService.delLoginUserByUserId(1L));
        assertTrue(redisCache.deleted.isEmpty());
    }

    @Test
    void propagatesRedisFailureSoCallerMustNotTouchDatabase()
    {
        redisCache.failScan = true;

        assertThrows(RuntimeException.class, () -> tokenService.delLoginUserByUserId(1L));
    }

    private TokenService newTokenService()
    {
        TokenService service = new TokenService();
        ReflectionTestUtils.setField(service, "redisCache", redisCache);
        return service;
    }

    private static String key(String uuid)
    {
        return CacheConstants.LOGIN_TOKEN_KEY + uuid;
    }

    private static class FakeRedisCache extends RedisCache
    {
        private final Map<String, LoginUser> sessions = new LinkedHashMap<>();

        private final List<String> deleted = new ArrayList<>();

        private boolean failScan;

        void put(String uuid, Long userId)
        {
            SysUser user = new SysUser();
            user.setUserId(userId);
            LoginUser loginUser = new LoginUser(userId, 100L, user, Set.of());
            loginUser.setToken(uuid);
            sessions.put(key(uuid), loginUser);
        }

        @Override
        public Collection<String> scanKeys(final String pattern)
        {
            if (failScan)
            {
                throw new RuntimeException("redis unavailable");
            }
            String prefix = pattern.substring(0, pattern.length() - 1);
            List<String> matched = new ArrayList<>();
            for (String existing : sessions.keySet())
            {
                if (existing.startsWith(prefix))
                {
                    matched.add(existing);
                }
            }
            return matched;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T getCacheObject(final String key)
        {
            return (T) sessions.get(key);
        }

        @Override
        public boolean deleteObject(final String key)
        {
            deleted.add(key);
            return sessions.remove(key) != null;
        }
    }
}
