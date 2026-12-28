package com.bory.framework.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.junit.jupiter.api.Test;

/**
 * 幂等状态持久化：完成态回放、请求摘要防错参、租约过期接管、FAILED 回收、分批清理与仓储故障降级。
 */
class IdempotencyStorePersistenceTest
{
    private static final long BASE_TIME = 1_700_000_000_000L;

    private final long[] now = { BASE_TIME };

    private final FakeRepository repository = new FakeRepository();

    private static IdempotencyRecord inProgress(String token, String requestHash, long now)
    {
        return IdempotencyRecord.inProgress(token, requestHash, "RECEIPT_REVERSE", 1001L, 42L, now);
    }

    @Test
    void completedResultIsReplayedAfterRestartAndWrongHashIsRejected()
    {
        IdempotencyStore firstInstance = new IdempotencyStore(() -> now[0], repository);
        assertTrue(firstInstance.tryStart("idempotency_state:abc",
                inProgress("token-1", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        now[0] += 1000L;
        assertTrue(firstInstance.markCompleted("idempotency_state:abc", "token-1", 200, "200", "红冲成功",
                "{\"code\":200,\"msg\":\"红冲成功\"}", IdempotencyStore.RESULT_TTL));

        IdempotencyStore restarted = new IdempotencyStore(() -> now[0], repository);
        IdempotencyRecord replayed = restarted.read("idempotency_state:abc");

        assertNotNull(replayed);
        assertTrue(replayed.isCompleted());
        assertEquals("hash-a", replayed.requestHash());
        assertEquals(200, replayed.httpStatus());
        assertEquals("200", replayed.responseCode());
        assertEquals("红冲成功", replayed.responseSummary());
        assertEquals("{\"code\":200,\"msg\":\"红冲成功\"}", replayed.responseJson());

        assertFalse(restarted.tryStart("idempotency_state:abc",
                inProgress("token-wrong", "hash-b", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertFalse(restarted.tryStart("idempotency_state:abc",
                inProgress("token-2", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertEquals("token-1", restarted.read("idempotency_state:abc").token());
    }

    @Test
    void expiredInProgressLeaseIsTakenOverAfterRestartOnlyWithSameHash()
    {
        IdempotencyStore firstInstance = new IdempotencyStore(() -> now[0], repository);
        assertTrue(firstInstance.tryStart("idempotency_state:abc",
                inProgress("token-1", "hash-a", now[0]), IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));

        now[0] += IdempotencyStore.LOCK_TTL.toMillis();
        IdempotencyStore restarted = new IdempotencyStore(() -> now[0], repository);
        IdempotencyRecord stale = restarted.read("idempotency_state:abc");
        assertNotNull(stale);
        assertTrue(stale.isInProgress());
        assertTrue(stale.lockedUntilEpochMs() <= now[0]);

        assertFalse(restarted.tryStart("idempotency_state:abc",
                inProgress("token-wrong", "hash-b", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertEquals("token-1", restarted.read("idempotency_state:abc").token());

        assertTrue(restarted.tryStart("idempotency_state:abc",
                inProgress("token-2", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertEquals("token-2", restarted.read("idempotency_state:abc").token());
        assertFalse(restarted.markCompleted("idempotency_state:abc", "token-1", 200,
                "{\"code\":200}", IdempotencyStore.RESULT_TTL));
        assertTrue(restarted.markCompleted("idempotency_state:abc", "token-2", 200,
                "{\"code\":200}", IdempotencyStore.RESULT_TTL));
    }

    @Test
    void releasedRecordBecomesFailedAndCanOnlyBeRetriedWithSameHash()
    {
        IdempotencyStore firstInstance = new IdempotencyStore(() -> now[0], repository);
        assertTrue(firstInstance.tryStart("idempotency_state:abc",
                inProgress("token-1", "hash-a", now[0]), IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));

        IdempotencyStore restarted = new IdempotencyStore(() -> now[0], repository);
        assertFalse(restarted.releaseIfInProgress("idempotency_state:abc", "token-other"));
        IdempotencyRecord stillRunning = restarted.read("idempotency_state:abc");
        assertNotNull(stillRunning);
        assertTrue(stillRunning.isInProgress());

        assertTrue(restarted.releaseIfInProgress("idempotency_state:abc", "token-1"));
        IdempotencyRecord failed = restarted.read("idempotency_state:abc");
        assertNotNull(failed);
        assertTrue(failed.isFailed());
        assertEquals(IdempotencyRecord.CODE_RELEASED, failed.responseCode());
        assertTrue(failed.lockedUntilEpochMs() <= now[0]);

        assertFalse(restarted.tryStart("idempotency_state:abc",
                inProgress("token-wrong", "hash-b", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertTrue(restarted.tryStart("idempotency_state:abc",
                inProgress("token-2", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertEquals("token-2", restarted.read("idempotency_state:abc").token());
    }

    @Test
    void repositoryFailuresDegradeToInProcessState()
    {
        IdempotencyStore store = new IdempotencyStore(() -> now[0], repository);
        repository.failing = true;

        assertTrue(store.tryStart("idempotency_state:fallback",
                inProgress("token-1", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertNotNull(store.read("idempotency_state:fallback"));
        assertTrue(store.markCompleted("idempotency_state:fallback", "token-1", 200,
                "{\"code\":200}", IdempotencyStore.RESULT_TTL));
        assertTrue(store.read("idempotency_state:fallback").isCompleted());
        assertFalse(store.releaseIfInProgress("idempotency_state:fallback", "token-1"));

        assertTrue(store.tryStart("idempotency_state:fallback-2",
                inProgress("token-2", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        assertTrue(store.releaseIfInProgress("idempotency_state:fallback-2", "token-2"));
        assertNull(store.read("idempotency_state:fallback-2"));
    }

    @Test
    void cleanupExpiredReclaimsExpiredLeasesAsFailedWithLeaseExpiredCode()
    {
        IdempotencyStore store = new IdempotencyStore(() -> now[0], repository);
        assertTrue(store.tryStart("idempotency_state:zombie",
                inProgress("token-1", "hash-a", now[0]),
                IdempotencyStore.LOCK_TTL, IdempotencyStore.RESULT_TTL));
        now[0] += IdempotencyStore.LOCK_TTL.toMillis();

        int processed = store.cleanupExpired();

        assertEquals(1, repository.reclaimCalls);
        assertEquals(1, processed);
        IdempotencyRecord reclaimed = repository.findActive("idempotency_state:zombie", now[0]);
        assertNotNull(reclaimed);
        assertTrue(reclaimed.isFailed());
        assertEquals(IdempotencyRecord.CODE_LEASE_EXPIRED, reclaimed.responseCode());
        assertEquals(IdempotencyRecord.CODE_LEASE_EXPIRED, store.read("idempotency_state:zombie").responseCode());

        now[0] += IdempotencyStore.RESULT_TTL.toMillis();
        int removed = store.cleanupExpired();
        assertEquals(1, removed);
        assertNull(repository.findActive("idempotency_state:zombie", now[0]));
    }

    @Test
    void cleanupExpiredDeletesTerminalRowsInBatchesOfOneThousand()
    {
        for (int i = 0; i < 1001; i++)
        {
            repository.seed("idempotency_state:expired-" + i,
                    IdempotencyRecord.completed("token-" + i, "hash-" + i, 200, "{}", BASE_TIME)
                            .scheduledAt(now[0] - 2000L, now[0] - 1000L, now[0] - 1000L));
        }
        IdempotencyStore store = new IdempotencyStore(() -> now[0], repository);

        int processed = store.cleanupExpired();

        assertEquals(1001, processed);
        assertEquals(2, repository.deleteBatchCalls);
        assertEquals(1000, repository.lastBatchLimit);
        assertEquals(1001, repository.deletedTerminal);
        assertTrue(repository.rows.isEmpty());
    }

    @Test
    void cleanupExpiredSwallowsRepositoryFailure()
    {
        IdempotencyStore store = new IdempotencyStore(() -> now[0], repository);
        assertTrue(store.tryStart("idempotency_state:stale",
                inProgress("token-stale", "hash-a", now[0]), IdempotencyStore.LOCK_TTL));
        now[0] += IdempotencyStore.LOCK_TTL.toMillis();
        repository.failing = true;

        int processed = store.cleanupExpired();

        assertEquals(1, processed, "仓储失败时至少应清理进程内过期条目");
        assertNull(store.read("idempotency_state:stale"));
    }

    @Test
    void sweepPeriodicallyInvokesRepositoryCleanup()
    {
        IdempotencyStore store = new IdempotencyStore(() -> now[0], repository);
        for (int i = 0; i < 256; i++)
        {
            assertTrue(store.tryStart("idempotency_state:k" + i,
                    inProgress("token-" + i, "hash-a", now[0]), IdempotencyStore.LOCK_TTL));
        }

        assertTrue(repository.reclaimCalls > 0);
        assertTrue(repository.deleteBatchCalls > 0);
    }

    private static final class FakeRepository implements IdempotencyRepository
    {
        private final Map<String, IdempotencyRecord> rows = new HashMap<>();

        private boolean failing;

        private int reclaimCalls;

        private int deleteBatchCalls;

        private int lastBatchLimit;

        private int deletedTerminal;

        void seed(String key, IdempotencyRecord record)
        {
            rows.put(key, record);
        }

        @Override
        public IdempotencyRecord findActive(String stateKey, long nowMillis)
        {
            failIfNeeded();
            IdempotencyRecord row = rows.get(stateKey);
            if (row == null || row.expiresAtEpochMs() <= nowMillis)
            {
                return null;
            }
            return row;
        }

        @Override
        public boolean tryStart(String stateKey, IdempotencyRecord record, long nowMillis)
        {
            failIfNeeded();
            IdempotencyRecord existing = rows.get(stateKey);
            if (existing != null && existing.expiresAtEpochMs() > nowMillis)
            {
                boolean reclaimable = existing.isFailed()
                        || (existing.isInProgress() && existing.lockedUntilEpochMs() <= nowMillis);
                if (!reclaimable || !Objects.equals(existing.requestHash(), record.requestHash()))
                {
                    return false;
                }
                rows.put(stateKey, record);
                return true;
            }
            rows.put(stateKey, record);
            return true;
        }

        @Override
        public boolean markCompleted(String stateKey, String token, IdempotencyRecord completed, long nowMillis)
        {
            failIfNeeded();
            IdempotencyRecord existing = rows.get(stateKey);
            if (existing == null || existing.expiresAtEpochMs() <= nowMillis
                    || !existing.isInProgress() || !token.equals(existing.token())
                    || existing.lockedUntilEpochMs() <= nowMillis)
            {
                return false;
            }
            rows.put(stateKey, existing.completedAt(nowMillis, completed.expiresAtEpochMs(),
                    completed.httpStatus(), completed.responseCode(), completed.responseSummary(),
                    completed.responseJson()));
            return true;
        }

        @Override
        public boolean releaseIfInProgress(String stateKey, String token, long nowMillis)
        {
            failIfNeeded();
            IdempotencyRecord existing = rows.get(stateKey);
            if (existing == null || !existing.isInProgress() || !token.equals(existing.token()))
            {
                return false;
            }
            rows.put(stateKey, existing.failedAt(nowMillis, IdempotencyRecord.CODE_RELEASED));
            return true;
        }

        @Override
        public int reclaimExpiredLeases(long nowMillis)
        {
            failIfNeeded();
            reclaimCalls++;
            int reclaimed = 0;
            List<String> keys = new ArrayList<>(rows.keySet());
            for (String key : keys)
            {
                IdempotencyRecord row = rows.get(key);
                if (row != null && row.isInProgress() && row.lockedUntilEpochMs() <= nowMillis)
                {
                    rows.put(key, row.failedAt(nowMillis, IdempotencyRecord.CODE_LEASE_EXPIRED));
                    reclaimed++;
                }
            }
            return reclaimed;
        }

        @Override
        public int deleteExpiredTerminal(long nowMillis, int limit)
        {
            failIfNeeded();
            deleteBatchCalls++;
            lastBatchLimit = limit;
            List<String> keys = rows.entrySet().stream()
                    .filter(entry -> entry.getValue().expiresAtEpochMs() <= nowMillis
                            && (entry.getValue().isCompleted() || entry.getValue().isFailed()))
                    .sorted(Comparator.comparingLong(entry -> entry.getValue().expiresAtEpochMs()))
                    .map(Map.Entry::getKey)
                    .limit(limit)
                    .toList();
            for (String key : keys)
            {
                rows.remove(key);
            }
            deletedTerminal += keys.size();
            return keys.size();
        }

        private void failIfNeeded()
        {
            if (failing)
            {
                throw new IllegalStateException("repository unavailable");
            }
        }
    }
}
