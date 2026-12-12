package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.ReflectionUtils;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.redis.RedisCache;
import com.bory.framework.config.FastJson2JsonRedisSerializer;

/**
 * BORY-12-0071：会话写入 Redis 前必须剥离口令散列。
 * <p>
 * login_tokens 的唯一写入点是 TokenService.refreshToken。散列剥离必须落在这个咽喉点本身，
 * 而不是只依赖调用方（SysLoginService.login）记得调 eraseCredentials——任何新调用方携带
 * 未清除散列的 LoginUser 调 setLoginUser/refreshToken 都不允许把 BCrypt 散列持久化进 Redis。
 * 断言对象是 setCacheObject 调用时刻序列化出的真实字节（模拟 FastJson2JsonRedisSerializer
 * 的线上行为），而非事后再看内存对象。
 */
class TokenServiceSessionSanitizeTest
{
    private static final String PASSWORD_HASH = "$2a$10$abcdefghijklmnopqrstuvwx";

    private final CapturingRedisCache redisCache = new CapturingRedisCache();

    private final TokenService tokenService = newTokenService();

    /** 携带散列的 LoginUser 直接走 refreshToken，落盘字节不得含散列或 password 键 */
    @Test
    void refreshTokenMustNotPersistPasswordHash()
    {
        LoginUser loginUser = newSession("t-1", "tester", PASSWORD_HASH);

        tokenService.refreshToken(loginUser);

        String stored = redisCache.storedValue(0);
        assertTrue(redisCache.keys.size() == 1, "会话应恰好写入一次");
        assertFalse(stored.contains("2a$10"), "Redis 会话值不得包含 BCrypt 散列,实际=" + stored);
        assertFalse(stored.toLowerCase().contains("password"), "Redis 会话值不得包含 password 键,实际=" + stored);
    }

    /** setCacheObject 调用时刻传入的对象即已剥离散列（不依赖序列化器注解兜底） */
    @Test
    void objectPassedToRedisHasHashErasedAtWriteTime()
    {
        LoginUser loginUser = newSession("t-2", "tester", PASSWORD_HASH);

        tokenService.refreshToken(loginUser);

        LoginUser captured = redisCache.captured(0);
        assertNull(captured.getUser().getPassword(), "写入 Redis 的瞬间会话对象不得携带散列");
    }

    /** 写后恢复：内存对象语义不变，避免影响同请求内后续读 getPassword() 的调用方 */
    @Test
    void inMemoryObjectKeepsPasswordAfterRefresh()
    {
        LoginUser loginUser = newSession("t-3", "tester", PASSWORD_HASH);

        tokenService.refreshToken(loginUser);

        assertEquals(PASSWORD_HASH, loginUser.getUser().getPassword(),
                "剥离只应作用于落盘瞬间，不应永久改动会话内存对象（兼容 Q004 吊销与 profile 流程）");
    }

    /** setLoginUser 复用同一咽喉点，散列同样不得落盘 */
    @Test
    void setLoginUserMustNotPersistPasswordHash()
    {
        LoginUser loginUser = newSession("t-4", "tester", PASSWORD_HASH);

        tokenService.setLoginUser(loginUser);

        assertFalse(redisCache.storedValue(0).contains("2a$10"));
    }

    /** 无 user 或无散列的会话刷新不得因剥离逻辑抛错 */
    @Test
    void refreshTokenToleratesAbsentPassword()
    {
        LoginUser loginUser = newSession("t-5", "tester", null);

        assertDoesNotThrow(() -> tokenService.refreshToken(loginUser));
        assertFalse(redisCache.storedValue(0).contains("password"));
    }

    /**
     * 探针（红阶段实测）：FastJson2JsonRedisSerializer 2.0.66 目前恰好遵从 SysUser.getPassword()
     * 上的 Jackson @JsonProperty(WRITE_ONLY)，未剥离的散列不会进 JSON 字节——这意味着字节级保护
     * 只是一层注解巧合，注解被删或序列化器更换（如切 GenericJackson2）即裸奔。
     * 故本测试反向防漂移：钉住该注解存在，同时真正的保证是上面的写入瞬间对象剥离。
     */
    @Test
    void writeOnlyAnnotationOnGetPasswordMustNotBeRemoved()
    {
        JsonProperty annotation = ReflectionUtils.findMethod(SysUser.class, "getPassword")
                .getAnnotation(JsonProperty.class);

        assertNotNull(annotation, "SysUser.getPassword 的 Jackson 出参保护注解不得删除（见方法注释）");
        assertEquals(JsonProperty.Access.WRITE_ONLY, annotation.access());
    }

    private TokenService newTokenService()
    {
        TokenService service = new TokenService();
        ReflectionTestUtils.setField(service, "redisCache", redisCache);
        ReflectionTestUtils.setField(service, "expireTime", 30);
        return service;
    }

    private static LoginUser newSession(String token, String username, String hash)
    {
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setUserName(username);
        user.setPassword(hash);
        LoginUser loginUser = new LoginUser(2L, 100L, user, Set.of());
        loginUser.setToken(token);
        return loginUser;
    }

    /** 在 setCacheObject 调用时刻用线上同款序列化器取字节快照，等价于真实落盘内容 */
    private static class CapturingRedisCache extends RedisCache
    {
        private static final FastJson2JsonRedisSerializer<Object> SERIALIZER =
                new FastJson2JsonRedisSerializer<>(Object.class);

        private final List<String> keys = new ArrayList<>();

        private final List<String> values = new ArrayList<>();

        private final List<LoginUser> snapshots = new ArrayList<>();

        @Override
        @SuppressWarnings("unchecked")
        public <T> void setCacheObject(final String key, final T value, final Integer timeout, final TimeUnit timeUnit)
        {
            keys.add(key);
            values.add(new String(SERIALIZER.serialize(value), StandardCharsets.UTF_8));
            // 存一份写入瞬间的散列快照（后续会被恢复，必须在此刻取值）
            LoginUser src = (LoginUser) value;
            SysUser copy = new SysUser();
            copy.setUserId(src.getUserId());
            copy.setUserName(src.getUsername());
            copy.setPassword(src.getUser().getPassword());
            LoginUser snap = new LoginUser(src.getUserId(), src.getDeptId(), copy, Set.of());
            snapshots.add(snap);
        }

        String storedValue(int index)
        {
            return values.get(index);
        }

        LoginUser captured(int index)
        {
            return snapshots.get(index);
        }
    }
}
