package com.bory.scm.supplier.bank.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import com.bory.common.exception.ServiceException;

class SupplierBankAccountCipherTest
{
    private static final String KEY = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void sealProducesMaskedAndHmacWithoutExposingPlainAccount()
    {
        SupplierBankAccountCipher cipher = new SupplierBankAccountCipher(KEY);

        SupplierBankAccountCipher.SealedAccountNo sealed = cipher.seal("6222 0202 0000 1234");

        assertEquals("V1", sealed.keyVersion());
        assertEquals("****1234", sealed.masked());
        assertFalse(sealed.encrypted().contains("6222020200001234"));
        assertEquals(64, sealed.hmac().length());
        assertEquals(sealed.hmac(), cipher.hmac("6222-0202-0000-1234"));
        assertEquals("6222020200001234", cipher.decrypt(sealed.encrypted()));
        assertTrue(sealed.encrypted().length() <= 512);
    }

    @Test
    void sealUsesRandomIvAndRejectsInvalidInput()
    {
        SupplierBankAccountCipher cipher = new SupplierBankAccountCipher(KEY);

        SupplierBankAccountCipher.SealedAccountNo first = cipher.seal("6222020200001234");
        SupplierBankAccountCipher.SealedAccountNo second = cipher.seal("6222020200001234");

        assertNotEquals(first.encrypted(), second.encrypted());
        assertEquals(first.hmac(), second.hmac());
        assertEquals(first.masked(), second.masked());
        assertThrows(ServiceException.class, () -> cipher.seal("0000"));
        assertThrows(ServiceException.class, () -> cipher.seal("12AB"));
    }

    @Test
    void missingOrInvalidKeyFailsClosedOnUse()
    {
        SupplierBankAccountCipher blank = new SupplierBankAccountCipher(" ");
        assertThrows(ServiceException.class, () -> blank.seal("6222020200001234"));
        assertThrows(ServiceException.class, () -> blank.hmac("6222020200001234"));

        String shortKey = Base64.getEncoder().encodeToString("short".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalStateException.class, () -> new SupplierBankAccountCipher(shortKey));
    }
}
