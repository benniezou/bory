package com.bory.scm.supplier.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.bory.scm.supplier.domain.SupplierContact;

/**
 * BORY-12-0363：供应商联系人手机号/邮箱默认掩码，掩码值需幂等，避免二次脱敏变形。
 */
class SupplierMaskUtilsTest
{
    @Test
    void maskMobileKeepsPrefixAndSuffix()
    {
        assertEquals("138****8000", SupplierMaskUtils.maskMobile("13812348000"));
        assertEquals("138****8000", SupplierMaskUtils.maskMobile("138****8000"));
        assertEquals("1****8", SupplierMaskUtils.maskMobile("128"));
        assertEquals("****", SupplierMaskUtils.maskMobile("12"));
        assertNull(SupplierMaskUtils.maskMobile(null));
        assertEquals("", SupplierMaskUtils.maskMobile(""));
    }

    @Test
    void maskEmailKeepsDomainAndPartialLocal()
    {
        assertEquals("bu***@example.com", SupplierMaskUtils.maskEmail("buyer@example.com"));
        assertEquals("a***@x.com", SupplierMaskUtils.maskEmail("ab@x.com"));
        assertEquals("a***@x.com", SupplierMaskUtils.maskEmail("a@x.com"));
        assertEquals("n***", SupplierMaskUtils.maskEmail("no-at"));
        assertEquals("***", SupplierMaskUtils.maskEmail("x"));
        assertEquals("bu***@example.com", SupplierMaskUtils.maskEmail("bu***@example.com"));
        assertNull(SupplierMaskUtils.maskEmail(null));
    }

    @Test
    void maskSensitiveMasksBothContactFields()
    {
        SupplierContact contact = new SupplierContact();
        contact.setMobile("13812348000");
        contact.setEmail("buyer@example.com");

        SupplierMaskUtils.maskSensitive(contact);

        assertEquals("138****8000", contact.getMobile());
        assertEquals("bu***@example.com", contact.getEmail());
    }
}
