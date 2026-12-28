package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * N-58：缓存键内标识摘要必须为稳定 SHA-256 十六进制，且不泄漏明文。
 */
class CacheKeyUtilsTest
{
    private static final String ALICE_SHA256 =
            "2bd806c97f0e00af1a1fc3328fa763a9269723c8db8fac4f93af71db186d6e90";

    private static final String EMPTY_SHA256 =
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    @Test
    void digestMatchesSha256ForKnownVector()
    {
        assertEquals(ALICE_SHA256, CacheKeyUtils.digest("alice"));
    }

    @Test
    void digestIsLowercaseHexOfFixedLength()
    {
        String digest = CacheKeyUtils.digest("admin");

        assertEquals(64, digest.length());
        assertTrue(digest.matches("[0-9a-f]{64}"), digest);
    }

    @Test
    void digestDoesNotContainPlaintextIdentifier()
    {
        String digest = CacheKeyUtils.digest("alice");

        assertFalse(digest.contains("alice"));
    }

    @Test
    void digestDiffersForDifferentIdentifiers()
    {
        assertNotEquals(CacheKeyUtils.digest("alice"), CacheKeyUtils.digest("bob"));
    }

    @Test
    void nullAndEmptyDigestToSha256OfEmptyString()
    {
        assertEquals(EMPTY_SHA256, CacheKeyUtils.digest(null));
        assertEquals(EMPTY_SHA256, CacheKeyUtils.digest(""));
    }

    @Test
    void digestIsStableAcrossInvocations()
    {
        assertEquals(CacheKeyUtils.digest("10.0.0.7"), CacheKeyUtils.digest("10.0.0.7"));
    }
}
