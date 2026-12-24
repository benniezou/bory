package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

    /** Q031/BORY-12-0073：32 位字母表顺序串长度达标但属常见弱值，必须拒绝 */
    @Test
    void rejectsAlphabetSequentialSecretOf32Characters()
    {
        String secret = "abcdefghijklmnopqrstuvwxyz123456";
        assertEquals(32, secret.length());

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> validate(secret));

        assertFalse(ex.getMessage().contains(secret), "异常信息不得包含密钥原文");
    }

    /** Q031/BORY-12-0073：常见弱词根整串循环重复（如 secret×6）视为弱值 */
    @Test
    void rejectsRepeatedWeakRoot()
    {
        assertThrows(IllegalStateException.class, () -> validate("secret".repeat(6)));
        assertThrows(IllegalStateException.class, () -> validate("changeme".repeat(5) + "ch"));
    }

    /** Q031/BORY-12-0073：字符多样性过低（如 ab 交替 40 位）属低熵弱值 */
    @Test
    void rejectsLowCharDiversity()
    {
        assertThrows(IllegalStateException.class, () -> validate("ab".repeat(20)));
    }

    /** Q031/BORY-12-0073：数字升序循环串（纯数字之外的连续序列）视为弱值 */
    @Test
    void rejectsDigitRunSecret()
    {
        assertThrows(IllegalStateException.class, () -> validate("0123456789012345678901234567890123456789"));
    }

    /** 按模板 openssl rand -base64 形态生成的高熵密钥必须放行 */
    @Test
    void acceptsRandomBase64LikeSecret()
    {
        assertDoesNotThrow(() -> validate("Kq7#mT2xL9vB4nZs8Wc1Jf6Ph3Rg5Yt0uEi7Oa2Sd9Fk4Ml6Nb8Xc1Zv3Qw5Er7Ty"));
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
