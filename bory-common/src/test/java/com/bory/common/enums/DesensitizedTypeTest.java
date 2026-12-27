package com.bory.common.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

/**
 * R3-10：新增纳税人识别号、注册号脱敏类型的确定性掩码、短串/空值安全及既有类型不回归。
 */
class DesensitizedTypeTest
{
    @Test
    void taxpayerNoMasksMiddleAndKeepsEdges()
    {
        String masked = DesensitizedType.TAXPAYER_NO.desensitizer().apply("91310115MA1K4ABCDE");
        assertEquals("9131**********BCDE", masked);
        assertFalse(masked.contains("0115MA1K4A"));
        assertEquals("9131**********BCDE",
                DesensitizedType.TAXPAYER_NO.desensitizer().apply("  91310115MA1K4ABCDE  "));
    }

    @Test
    void registrationNoMasksMiddleAndKeepsEdges()
    {
        String masked = DesensitizedType.REGISTRATION_NO.desensitizer().apply("310115000123456");
        assertEquals("3101*******3456", masked);
        assertFalse(masked.contains("1500012"));
    }

    @Test
    void identifierMaskingScalesByLength()
    {
        assertEquals("*", DesensitizedType.TAXPAYER_NO.desensitizer().apply("A"));
        assertEquals("****", DesensitizedType.TAXPAYER_NO.desensitizer().apply("1234"));
        assertEquals("1***5", DesensitizedType.TAXPAYER_NO.desensitizer().apply("12345"));
        assertEquals("1******8", DesensitizedType.REGISTRATION_NO.desensitizer().apply("12345678"));
        assertEquals("12*****89", DesensitizedType.TAXPAYER_NO.desensitizer().apply("123456789"));
        assertEquals("12********12", DesensitizedType.REGISTRATION_NO.desensitizer().apply("123456789012"));
        assertEquals("1234*****0123", DesensitizedType.TAXPAYER_NO.desensitizer().apply("1234567890123"));
    }

    @Test
    void identifierMaskingIsSafeForBlankAndNullValues()
    {
        assertEquals("", DesensitizedType.TAXPAYER_NO.desensitizer().apply(null));
        assertEquals("", DesensitizedType.REGISTRATION_NO.desensitizer().apply(null));
        assertEquals("", DesensitizedType.TAXPAYER_NO.desensitizer().apply(""));
        assertEquals("", DesensitizedType.REGISTRATION_NO.desensitizer().apply(""));
        assertEquals("", DesensitizedType.TAXPAYER_NO.desensitizer().apply("   "));
        assertEquals("", DesensitizedType.REGISTRATION_NO.desensitizer().apply("   "));
    }

    @Test
    void existingDesensitizedTypesRemainUnchanged()
    {
        assertEquals("138****5678", DesensitizedType.PHONE.desensitizer().apply("13812345678"));
        assertEquals("********5678", DesensitizedType.TELEPHONE.desensitizer().apply("021-12345678"));
        assertEquals("z****@example.com", DesensitizedType.EMAIL.desensitizer().apply("zhangsan@example.com"));
    }
}
