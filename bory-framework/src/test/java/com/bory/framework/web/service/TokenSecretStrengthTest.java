package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * S725-001：TOKEN_SECRET 启动强度校验，长度不足或弱值必须 fail-fast，且异常信息不得回显密钥。
 */
class TokenSecretStrengthTest
{
    @Test
    void rejectsSecretShorterThan32Characters()
    {
        String secret = mixed(31);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> validate(secret));

        assertFalse(ex.getMessage().contains(secret), "异常信息不得包含密钥原文");
    }

    @Test
    void acceptsSecretOf32MixedCharacters()
    {
        assertDoesNotThrow(() -> validate(mixed(32)));
    }

    @Test
    void rejectsBlankSecret()
    {
        assertThrows(IllegalStateException.class, () -> validate("   "));
    }

    @Test
    void rejectsSingleRepeatedCharacter()
    {
        assertThrows(IllegalStateException.class, () -> validate("a".repeat(40)));
    }

    @Test
    void rejectsDigitsOnly()
    {
        assertThrows(IllegalStateException.class, () -> validate("1".repeat(40)));
    }

    private void validate(String secret)
    {
        TokenService service = new TokenService();
        ReflectionTestUtils.setField(service, "secret", secret);
        service.validateSecret();
    }

    private static String mixed(int length)
    {
        String unit = "Ab1!xZ9";
        return unit.repeat(length / unit.length() + 1).substring(0, length);
    }
}
