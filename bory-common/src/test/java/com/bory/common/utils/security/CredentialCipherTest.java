package com.bory.common.utils.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;

/**
 * CredentialCipher 单测（Q032/BORY-12-0074）：
 * 加密往返、双读兼容（存量明文透传）、密文格式、掩码与篡改检测。
 */
class CredentialCipherTest
{
    /** 固定测试密钥（Base64 的 32 字节），与任何部署环境无关 */
    private static final String TEST_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private CredentialCipher cipher()
    {
        return new CredentialCipher(TEST_KEY);
    }

    @Test
    @DisplayName("加密往返：密文带 ENC: 前缀、不含明文，decryptCompat 还原")
    void roundTrip()
    {
        CredentialCipher c = cipher();
        String plain = "P@ss w0rd 中文";
        String stored = c.encrypt(plain);
        assertTrue(stored.startsWith(CredentialCipher.CIPHER_PREFIX));
        assertNotEquals(plain, stored);
        // 密文是 Base64 载荷，明文子串不应出现在落库值里
        assertTrue(!stored.contains("P@ss"));
        assertEquals(plain, c.decryptCompat(stored));
    }

    @Test
    @DisplayName("同一明文两次加密密文不同（随机 IV），GCM 语义正确")
    void randomIv()
    {
        CredentialCipher c = cipher();
        assertNotEquals(c.encrypt("same-secret"), c.encrypt("same-secret"));
    }

    @Test
    @DisplayName("双读兼容：无 ENC: 前缀的存量明文原样返回")
    void legacyPlaintextPassesThrough()
    {
        CredentialCipher c = cipher();
        assertEquals("legacy12345678", c.decryptCompat("legacy12345678"));
        assertEquals("", c.decryptCompat(""));
        assertEquals(null, c.decryptCompat(null));
    }

    @Test
    @DisplayName("双读兼容：密钥未配置时读存量明文不抛错，加密才抛错")
    void blankKeyAllowsLegacyRead()
    {
        CredentialCipher c = new CredentialCipher("");
        assertEquals("plain", c.decryptCompat("plain"));
        assertThrows(ServiceException.class, () -> c.encrypt("plain"));
        assertThrows(ServiceException.class, () -> c.decryptCompat(CredentialCipher.CIPHER_PREFIX + "AAAA"));
    }

    @Test
    @DisplayName("encrypt 幂等：已带 ENC: 前缀的值不二次加密")
    void encryptIdempotent()
    {
        CredentialCipher c = cipher();
        String once = c.encrypt("secret");
        assertEquals(once, c.encrypt(once));
    }

    @Test
    @DisplayName("篡改密文认证标签失败抛 ServiceException")
    void tamperDetected()
    {
        CredentialCipher c = cipher();
        String stored = c.encrypt("secret-value");
        String tampered = stored.substring(0, stored.length() - 4) + "AAAA";
        assertThrows(ServiceException.class, () -> c.decryptCompat(tampered));
    }

    @Test
    @DisplayName("mask：明文与密文都还原后打星，不泄漏长度")
    void maskHidesEverything()
    {
        CredentialCipher c = cipher();
        assertEquals(CredentialCipher.MASK, c.mask(c.encrypt("a-long-plain-secret")));
        assertEquals(CredentialCipher.MASK, c.mask("legacy-plain"));
        assertEquals("", c.mask(""));
        assertEquals(null, c.mask(null));
    }

    @Test
    @DisplayName("isMasked 识别全星掩码值，不误判正常凭据")
    void maskedDetection()
    {
        CredentialCipher c = cipher();
        assertTrue(c.isMasked("******"));
        assertTrue(c.isMasked("****"));
        assertTrue(!c.isMasked("real-secret"));
        assertTrue(!c.isMasked(null));
    }

    @Test
    @DisplayName("非法 Base64 密钥直接拒绝构造；非 32 字节同样拒绝")
    void keyValidation()
    {
        assertThrows(IllegalStateException.class, () -> new CredentialCipher("not-base64!!"));
        assertThrows(IllegalStateException.class, () -> new CredentialCipher("c2hvcnQ="));
    }
}
