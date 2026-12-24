package com.bory.scm.supplier.master.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import com.bory.common.exception.ServiceException;

class SupplierRegistrationCipherTest
{
    private static final String KEY = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void encryptsWithRandomIvAndDecryptsNormalizedPlaintext()
    {
        SupplierRegistrationCipher cipher = new SupplierRegistrationCipher(KEY);
        String first = cipher.encrypt("9131-0000 abc");
        String second = cipher.encrypt("9131-0000 abc");

        assertNotEquals("91310000ABC", first);
        assertNotEquals(first, second);
        assertEquals("91310000ABC", cipher.decrypt(first));
        assertEquals("91310000ABC", cipher.decrypt(second));
    }

    @Test
    void hashIsStableAcrossFormattingAndDistinctForDifferentNumbers()
    {
        SupplierRegistrationCipher cipher = new SupplierRegistrationCipher(KEY);
        String hash = cipher.hash("9131-0000 abc");

        assertEquals(hash, cipher.hash(" 91310000ABC "));
        assertNotEquals(hash, cipher.hash("91310000ABD"));
        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }

    @Test
    void tamperedCiphertextIsRejected()
    {
        SupplierRegistrationCipher cipher = new SupplierRegistrationCipher(KEY);
        byte[] payload = Base64.getDecoder().decode(cipher.encrypt("91310000ABC"));
        payload[payload.length - 1] ^= 0x01;
        String tampered = Base64.getEncoder().encodeToString(payload);

        ServiceException e = assertThrows(ServiceException.class, () -> cipher.decrypt(tampered));
        assertTrue(e.getMessage().contains("无法解密") || e.getMessage().contains("解密失败"));
    }

    @Test
    void blankKeyFailsClosedWhenCryptographyIsUsed()
    {
        SupplierRegistrationCipher cipher = new SupplierRegistrationCipher(" ");

        ServiceException encryptError = assertThrows(ServiceException.class, () -> cipher.encrypt("91310000ABC"));
        assertTrue(encryptError.getMessage().contains("未配置"));
        ServiceException hashError = assertThrows(ServiceException.class, () -> cipher.hash("91310000ABC"));
        assertTrue(hashError.getMessage().contains("未配置"));
    }

    @Test
    void invalidKeyLengthIsRejectedAtConstruction()
    {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]);
        assertThrows(IllegalStateException.class, () -> new SupplierRegistrationCipher(shortKey));
    }
}
