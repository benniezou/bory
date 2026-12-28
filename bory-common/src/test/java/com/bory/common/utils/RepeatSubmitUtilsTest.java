package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * 业务幂等键请求头判定：仅写方法生效、空白与超长键按未携带处理。
 */
class RepeatSubmitUtilsTest
{
    private static final String KEY_128 = "k".repeat(128);

    private static final String KEY_129 = "k".repeat(129);

    @Test
    void normalizeTrimsAndAcceptsUpTo128Chars()
    {
        assertEquals("abc", RepeatSubmitUtils.normalizeIdempotencyKey("  abc  "));
        assertEquals(KEY_128, RepeatSubmitUtils.normalizeIdempotencyKey(KEY_128));
    }

    @Test
    void normalizeRejectsBlankNullAndOverlong()
    {
        assertNull(RepeatSubmitUtils.normalizeIdempotencyKey(null));
        assertNull(RepeatSubmitUtils.normalizeIdempotencyKey(""));
        assertNull(RepeatSubmitUtils.normalizeIdempotencyKey("   "));
        assertNull(RepeatSubmitUtils.normalizeIdempotencyKey(KEY_129));
    }

    @Test
    void hasIdempotencyKeyOnlyForWriteMethods()
    {
        assertTrue(RepeatSubmitUtils.hasIdempotencyKey("POST", "key-1"));
        assertTrue(RepeatSubmitUtils.hasIdempotencyKey("PUT", "key-1"));
        assertTrue(RepeatSubmitUtils.hasIdempotencyKey("PATCH", "key-1"));
        assertTrue(RepeatSubmitUtils.hasIdempotencyKey("delete", " key-1 "));

        assertFalse(RepeatSubmitUtils.hasIdempotencyKey("GET", "key-1"));
        assertFalse(RepeatSubmitUtils.hasIdempotencyKey("HEAD", "key-1"));
        assertFalse(RepeatSubmitUtils.hasIdempotencyKey("POST", "   "));
        assertFalse(RepeatSubmitUtils.hasIdempotencyKey("POST", KEY_129));
        assertFalse(RepeatSubmitUtils.hasIdempotencyKey(null, "key-1"));
    }

    @Test
    void protectRequiredKeepsAnnotationOrHeaderSemantics()
    {
        assertTrue(RepeatSubmitUtils.isProtectRequired("POST", null, true));
        assertTrue(RepeatSubmitUtils.isProtectRequired("POST", "true", false));
        assertTrue(RepeatSubmitUtils.isProtectRequired("PUT", " TRUE ", false));
        assertFalse(RepeatSubmitUtils.isProtectRequired("POST", "false", false));
        assertFalse(RepeatSubmitUtils.isProtectRequired("GET", "true", false));
        assertFalse(RepeatSubmitUtils.isProtectRequired("POST", null, false));
    }
}
