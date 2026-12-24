package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * P4-046：一次性随机初始密码必须满足 PasswordPolicy（长度 8-32、至少两类字符、非弱口令）。
 */
class PasswordGeneratorTest
{
    @Test
    void generatedPasswordPassesPolicy()
    {
        for (int i = 0; i < 200; i++)
        {
            String password = PasswordGenerator.generate();
            assertNull(PasswordPolicy.check(password), "生成的密码必须通过 PasswordPolicy: " + password);
            assertEquals(PasswordGenerator.LENGTH, password.length());
        }
    }

    @Test
    void generatedPasswordsAreDistinct()
    {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++)
        {
            seen.add(PasswordGenerator.generate());
        }
        assertTrue(seen.size() >= 199, "连续生成 200 个密码应几乎全部不同，实际=" + seen.size());
    }
}
