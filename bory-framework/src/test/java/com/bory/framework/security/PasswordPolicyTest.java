package com.bory.framework.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.bory.common.utils.PasswordPolicy;

/**
 * BORY-12-0070：设置/重置新密码的强度口径（长度 8-32、至少两类字符、弱口令黑名单）。
 */
class PasswordPolicyTest
{
    @Test
    void rejectsEmptyPassword()
    {
        assertEquals("密码不能为空", PasswordPolicy.check(null));
        assertEquals("密码不能为空", PasswordPolicy.check(""));
    }

    @Test
    void rejectsOutOfRangeLength()
    {
        assertTrue(PasswordPolicy.check("Ab1!").contains("8-32"));
        assertTrue(PasswordPolicy.check("Ab1!" + "x".repeat(30)).contains("8-32"));
    }

    @Test
    void rejectsCommonWeakPasswords()
    {
        assertTrue(PasswordPolicy.check("12345678").contains("过于简单"));
        assertTrue(PasswordPolicy.check("Password").contains("过于简单"));
        assertTrue(PasswordPolicy.check("ADMIN@123").contains("过于简单"));
    }

    @Test
    void rejectsSingleCharacterClass()
    {
        assertTrue(PasswordPolicy.check("abcdefgh").contains("两类"));
        assertTrue(PasswordPolicy.check("ABCDEFGH").contains("两类"));
        assertTrue(PasswordPolicy.check("99887766").contains("两类"));
        assertTrue(PasswordPolicy.check("!!!!!!!!").contains("两类"));
    }

    @Test
    void acceptsTwoOrMoreCharacterClasses()
    {
        assertNull(PasswordPolicy.check("abcdef12"));
        assertNull(PasswordPolicy.check("Abcdefgh"));
        assertNull(PasswordPolicy.check("abc-defg"));
        assertNull(PasswordPolicy.check("Ab1!xyz9"));
    }

    @Test
    void complexitySwitchOffKeepsLengthFloorOnly()
    {
        // 开关关闭：单类字符/弱口令黑名单均放行，但长度 8 下限不回落
        assertNull(PasswordPolicy.check("abcdefgh", false));
        assertNull(PasswordPolicy.check("12345678", false));
        assertTrue(PasswordPolicy.check("12345", false).contains("8-32"));
        assertEquals("密码不能为空", PasswordPolicy.check(null, false));
    }

    @Test
    void complexitySwitchOnMatchesDefaultOverload()
    {
        assertTrue(PasswordPolicy.check("abcdefgh", true).contains("两类"));
        assertTrue(PasswordPolicy.check("12345678", true).contains("过于简单"));
    }
}
