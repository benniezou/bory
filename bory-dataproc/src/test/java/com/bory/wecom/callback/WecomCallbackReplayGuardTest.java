package com.bory.wecom.callback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class WecomCallbackReplayGuardTest
{
    @Test
    void acceptsFreshRequestAndRejectsReplayOrStale()
    {
        WecomCallbackReplayGuard guard = new WecomCallbackReplayGuard(300, 8, Duration.ofSeconds(7200));
        String now = String.valueOf(System.currentTimeMillis() / 1000L);
        assertTrue(guard.checkAndRecord(now, "nonce-1"));
        assertEquals("REPLAY_DETECTED", assertThrows(WecomCallbackException.class,
                () -> guard.checkAndRecord(now, "nonce-1")).code());
        // 同一 nonce 换密文同样不得绕过
        assertEquals("REPLAY_DETECTED", assertThrows(WecomCallbackException.class,
                () -> guard.checkAndRecord(now, "nonce-1")).code());
        assertTrue(guard.checkAndRecord(now, "nonce-2"));
        assertEquals(2, guard.size());
        assertEquals("STALE_TIMESTAMP", assertThrows(WecomCallbackException.class,
                () -> guard.checkAndRecord(String.valueOf(Long.parseLong(now) - 600), "nonce-3")).code());
        assertEquals("STALE_TIMESTAMP", assertThrows(WecomCallbackException.class,
                () -> guard.checkAndRecord(String.valueOf(Long.parseLong(now) + 600), "nonce-4")).code());
        assertEquals("BAD_TIMESTAMP", assertThrows(WecomCallbackException.class,
                () -> guard.checkAndRecord("abc", "nonce-5")).code());
    }

    @Test
    void boundedCacheEvictsOldestEntries()
    {
        WecomCallbackReplayGuard guard = new WecomCallbackReplayGuard(300, 3, Duration.ofSeconds(60));
        String now = String.valueOf(System.currentTimeMillis() / 1000L);
        for (int i = 0; i < 10; i++)
        {
            guard.checkAndRecord(now, "n-" + i);
        }
        assertTrue(guard.size() <= 3);
    }
}
