package com.bory.framework.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/**
 * 单机幂等状态存储：租约/留存分离、原子抢占、完成态回写、令牌校验释放与本地过期清理。
 */
class IdempotencyStoreTest
{
    private static final long BASE_TIME = 1_700_000_000_000L;

    private final long[] now = { BASE_TIME };

    private final IdempotencyStore store = new IdempotencyStore(() -> now[0]);

    private static IdempotencyRecord inProgress(String token, String requestHash, long now)
    {
        return IdempotencyRecord.inProgress(token, requestHash, "SALES_DELIVERY_REVERSE", 123L, 42L, now);
    }

    @Test
    void readReturnsNullForMissingOrExpiredRecord()
    {
        assertNull(store.read("idempotency_state:missing"));

        assertTrue(store.tryStart("idempotency_state:abc",
                inProgress("token-1", "hash-a", now[0]), Duration.ofSeconds(120)));
        assertNotNull(store.read("idempotency_state:abc"));

        now[0] += Duration.ofSeconds(120).toMillis();
        assertNull(store.read("idempotency_state:abc"));
        assertNull(store.read(null));
    }

    @Test
    void tryStartOnlyOnceUntilExpiry()
    {
        IdempotencyRecord first = inProgress("token-1", "hash-a", now[0]);
        IdempotencyRecord second = inProgress("token-2", "hash-a", now[0]);

        assertTrue(store.tryStart("idempotency_state:abc", first, Duration.ofSeconds(120)));
        assertEquals("token-1", store.read("idempotency_state:abc").token());

        assertFalse(store.tryStart("idempotency_state:abc", second, Duration.ofSeconds(120)));
        assertEquals("token-1", store.read("idempotency_state:abc").token());

        now[0] += Duration.ofSeconds(119).toMillis();
        assertFalse(store.tryStart("idempotency_state:abc", second, Duration.ofSeconds(120)));
        assertEquals("token-1", store.read("idempotency_state:abc").token());

        now[0] += 1000L;
        assertTrue(store.tryStart("idempotency_state:abc", second, Duration.ofSeconds(120)));
        assertEquals("token-2", store.read("idempotency_state:abc").token());
    }

    @Test
    void expiredLeaseIsReclaimableBeforeRetentionExpiryOnlyWithSameRequestHash()
    {
        assertTrue(store.tryStart("idempotency_state:lease",
                inProgress("token-1", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        now[0] += IdempotencyStore.LOCK_TTL.toMillis();

        IdempotencyRecord held = store.read("idempotency_state:lease");
        assertNotNull(held);
        assertTrue(held.isInProgress());
        assertTrue(held.updatedAtEpochMs() < now[0]);

        assertFalse(store.tryStart("idempotency_state:lease",
                inProgress("token-wrong", "hash-b", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertEquals("token-1", store.read("idempotency_state:lease").token());

        assertTrue(store.tryStart("idempotency_state:lease",
                inProgress("token-2", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        IdempotencyRecord reclaimed = store.read("idempotency_state:lease");
        assertEquals("token-2", reclaimed.token());
        assertEquals("hash-a", reclaimed.requestHash());
        assertEquals(now[0] + IdempotencyStore.RESULT_TTL.toMillis(), reclaimed.expiresAtEpochMs());
    }

    @Test
    void markCompletedReplacesOwnedInProgressWithResultTtl()
    {
        assertTrue(store.tryStart("idempotency_state:abc",
                inProgress("token-1", "hash-a", now[0]), IdempotencyStore.LOCK_TTL));
        now[0] += Duration.ofSeconds(30).toMillis();

        boolean marked = store.markCompleted("idempotency_state:abc", "token-1", 200, "200", "红冲成功",
                "{\"code\":200,\"msg\":\"红冲成功\"}", IdempotencyStore.RESULT_TTL);

        assertTrue(marked);
        IdempotencyRecord completed = store.read("idempotency_state:abc");
        assertNotNull(completed);
        assertTrue(completed.isCompleted());
        assertEquals("token-1", completed.token());
        assertEquals("hash-a", completed.requestHash());
        assertEquals(Integer.valueOf(200), completed.httpStatus());
        assertEquals("200", completed.responseCode());
        assertEquals("红冲成功", completed.responseSummary());
        assertEquals("{\"code\":200,\"msg\":\"红冲成功\"}", completed.responseJson());
        assertEquals(now[0], completed.updatedAtEpochMs());
        assertEquals(now[0] + IdempotencyStore.RESULT_TTL.toMillis(), completed.expiresAtEpochMs());

        now[0] += IdempotencyStore.LOCK_TTL.toMillis();
        assertNotNull(store.read("idempotency_state:abc"));
        assertEquals("token-1", store.read("idempotency_state:abc").token());

        now[0] += IdempotencyStore.RESULT_TTL.toMillis() - IdempotencyStore.LOCK_TTL.toMillis();
        assertNull(store.read("idempotency_state:abc"));
    }

    @Test
    void markCompletedRejectsMissingMismatchedCompletedOrExpiredLeaseRecord()
    {
        assertFalse(store.markCompleted("idempotency_state:missing", "token-1", 200, "{}", Duration.ofHours(24)));
        assertFalse(store.markCompleted(null, "token-1", 200, "{}", Duration.ofHours(24)));
        assertFalse(store.markCompleted("idempotency_state:abc", null, 200, "{}", Duration.ofHours(24)));

        assertTrue(store.tryStart("idempotency_state:abc",
                inProgress("token-1", "hash-a", now[0]), Duration.ofSeconds(120)));
        assertFalse(store.markCompleted("idempotency_state:abc", "token-other", 200, "{}", Duration.ofHours(24)));
        assertTrue(store.read("idempotency_state:abc").isInProgress());

        assertTrue(store.markCompleted("idempotency_state:abc", "token-1", 200, "{\"v\":1}", Duration.ofHours(24)));
        assertEquals("{\"v\":1}", store.read("idempotency_state:abc").responseJson());
        assertFalse(store.markCompleted("idempotency_state:abc", "token-1", 200, "{\"v\":2}", Duration.ofHours(24)));

        assertTrue(store.tryStart("idempotency_state:lease-expired",
                inProgress("token-2", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        now[0] += IdempotencyStore.LOCK_TTL.toMillis();
        assertFalse(store.markCompleted("idempotency_state:lease-expired", "token-2", 200, "{}",
                IdempotencyStore.RESULT_TTL));
    }

    @Test
    void releaseIfInProgressOnlyRemovesOwnedInProgressRecord()
    {
        assertFalse(store.releaseIfInProgress("idempotency_state:missing", "token-1"));
        assertFalse(store.releaseIfInProgress(null, "token-1"));
        assertFalse(store.releaseIfInProgress("idempotency_state:abc", null));

        assertTrue(store.tryStart("idempotency_state:abc",
                inProgress("token-1", "hash-a", now[0]), Duration.ofSeconds(120)));
        assertFalse(store.releaseIfInProgress("idempotency_state:abc", "token-other"));
        assertTrue(store.read("idempotency_state:abc").isInProgress());

        assertTrue(store.releaseIfInProgress("idempotency_state:abc", "token-1"));
        assertNull(store.read("idempotency_state:abc"));
        assertFalse(store.releaseIfInProgress("idempotency_state:abc", "token-1"));

        assertTrue(store.tryStart("idempotency_state:completed",
                inProgress("token-2", "hash-a", now[0]), Duration.ofSeconds(120)));
        assertTrue(store.markCompleted("idempotency_state:completed", "token-2", 200, "{}", Duration.ofHours(24)));
        assertFalse(store.releaseIfInProgress("idempotency_state:completed", "token-2"));
        assertTrue(store.read("idempotency_state:completed").isCompleted());

        assertTrue(store.tryStart("idempotency_state:expired",
                inProgress("token-3", "hash-a", now[0]), Duration.ofSeconds(120)));
        now[0] += Duration.ofSeconds(120).toMillis();
        assertFalse(store.releaseIfInProgress("idempotency_state:expired", "token-3"));
        assertNull(store.read("idempotency_state:expired"));
    }

    @Test
    void tryStartRejectsNullOrNonPositiveTtls()
    {
        IdempotencyRecord record = inProgress("token-1", "hash-a", now[0]);
        assertFalse(store.tryStart("idempotency_state:abc", record, null));
        assertFalse(store.tryStart("idempotency_state:abc", record, Duration.ZERO));
        assertFalse(store.tryStart("idempotency_state:abc", record, Duration.ofMillis(-1)));
        assertFalse(store.tryStart("idempotency_state:abc", record, Duration.ofSeconds(1), null));
        assertFalse(store.tryStart("idempotency_state:abc", record, null, Duration.ofSeconds(1)));
        assertNull(store.read("idempotency_state:abc"));
    }

    @Test
    void concurrentTryStartHasSingleWinner() throws Exception
    {
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger winners = new AtomicInteger();
        List<Future<?>> futures = new java.util.ArrayList<>();
        try
        {
            for (int i = 0; i < threads; i++)
            {
                int index = i;
                futures.add(pool.submit(() -> {
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    boolean acquired = store.tryStart("idempotency_state:concurrent",
                            inProgress("token-" + index, "hash-a", now[0]),
                            IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL);
                    if (acquired)
                    {
                        winners.incrementAndGet();
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures)
            {
                future.get(5, TimeUnit.SECONDS);
            }
        }
        finally
        {
            pool.shutdownNow();
        }

        assertEquals(1, winners.get());
        IdempotencyRecord winner = store.read("idempotency_state:concurrent");
        assertNotNull(winner);
        assertTrue(winner.token().startsWith("token-"));
    }

    @Test
    void constantsMatchDocumentedTtls()
    {
        assertEquals(Duration.ofSeconds(120), IdempotencyStore.LOCK_TTL);
        assertEquals(Duration.ofDays(7), IdempotencyStore.RESULT_TTL);
    }
}
