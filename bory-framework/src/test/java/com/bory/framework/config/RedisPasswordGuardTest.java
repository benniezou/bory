package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * BORY-12-0071：生产档 Redis 口令 fail-fast；开发默认（空口令）保持兼容。
 */
class RedisPasswordGuardTest
{
    @Test
    void prodWithBlankPasswordMustFailFast()
    {
        assertThrows(IllegalStateException.class, () -> RedisPasswordGuard.validate(true, null));
        assertThrows(IllegalStateException.class, () -> RedisPasswordGuard.validate(true, ""));
        assertThrows(IllegalStateException.class, () -> RedisPasswordGuard.validate(true, "   "));
    }

    /** 生产档注入了非空口令则正常启动 */
    @Test
    void prodWithNonBlankPasswordPasses()
    {
        assertDoesNotThrow(() -> RedisPasswordGuard.validate(true, "s3cret-pass"));
    }

    /** 开发默认：未激活 prod 时空口令照常启动 */
    @Test
    void devAllowsEmptyPassword()
    {
        assertDoesNotThrow(() -> RedisPasswordGuard.validate(false, ""));
        assertDoesNotThrow(() -> RedisPasswordGuard.validate(false, null));
    }

    /** 异常信息只描述缺口，不携带任何口令内容 */
    @Test
    void failureMessageDoesNotLeakSecret()
    {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> RedisPasswordGuard.validate(true, " "));

        assertTrue(ex.getMessage().contains("REDIS_PASSWORD"));
        assertFalse(ex.getMessage().contains("s3cret-pass"));
    }
}
