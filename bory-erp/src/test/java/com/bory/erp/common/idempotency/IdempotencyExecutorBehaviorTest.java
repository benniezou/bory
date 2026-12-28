package com.bory.erp.common.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class IdempotencyExecutorBehaviorTest
{
    private static final Instant NOW = Instant.parse("2026-12-28T02:00:00Z");

    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static final String KEY = "REVERSE:RECEIPT:1001:v3";

    private static final String BIZ_TYPE = "RECEIPT_REVERSE";

    private static final String HASH_A = "hash-a";

    private static final String HASH_B = "hash-b";

    private static final long LEASE_SECONDS = 120L;

    private static final long TTL_SECONDS = 7L * 86400L;

    private IdempotencyRecordMapper mapper;

    private IdempotencyExecutor executor;

    @BeforeEach
    void setUp()
    {
        mapper = mock(IdempotencyRecordMapper.class);
        executor = new IdempotencyExecutor(mapper, CLOCK);
    }

    @Test
    void firstAcquisitionRunsBusinessAndMarksCompleted()
    {
        when(mapper.insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW)).thenReturn(1);
        AtomicInteger calls = new AtomicInteger();

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(), () -> {
            calls.incrementAndGet();
            return new ReversalResult("RV-1");
        }, r -> "reversalDocNo=" + r.reversalDocNo());

        assertFalse(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("SUCCESS", result.responseCode());
        assertEquals("reversalDocNo=RV-1", result.responseSummary());
        assertEquals("RV-1", result.data().reversalDocNo());
        assertEquals(1, calls.get());
        verify(mapper).insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW);
        verify(mapper).markCompleted(KEY, "SUCCESS", "reversalDocNo=RV-1", NOW);
        verify(mapper, never()).findByKey(anyString());
        verify(mapper, never()).markFailed(anyString(), anyString(), anyString(), any());
        verify(mapper, never()).takeoverRecord(anyString(), anyString(), anyString(), any(), any(), any(), any(),
                any());
    }

    @Test
    void duplicateKeyWithCompletedRecordReplaysWithoutRunningBusiness()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        IdempotencyRecord completed = record("COMPLETED", HASH_A, "SUCCESS", "reversalDocNo=RV-1",
                NOW.plusSeconds(LEASE_SECONDS));
        when(mapper.findByKey(KEY)).thenReturn(completed);
        AtomicInteger calls = new AtomicInteger();

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(), () -> {
            calls.incrementAndGet();
            return new ReversalResult("RV-NEW");
        }, r -> "reversalDocNo=" + r.reversalDocNo());

        assertTrue(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("SUCCESS", result.responseCode());
        assertEquals("reversalDocNo=RV-1", result.responseSummary());
        assertNull(result.data());
        assertEquals(0, calls.get());
        verify(mapper, atLeastOnce()).findByKey(KEY);
        verify(mapper, never()).markCompleted(anyString(), anyString(), anyString(), any());
        verify(mapper, never()).markFailed(anyString(), anyString(), anyString(), any());
        verify(mapper, never()).takeoverRecord(anyString(), anyString(), anyString(), any(), any(), any(), any(),
                any());
    }

    @Test
    void duplicateKeyWithDifferentRequestHashIsRejectedDuringAcquire()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        when(mapper.findByKey(KEY)).thenReturn(
                record("COMPLETED", HASH_B, "SUCCESS", "other", NOW.plusSeconds(LEASE_SECONDS)));
        AtomicInteger calls = new AtomicInteger();

        IdempotencyConflictException ex = assertThrows(IdempotencyConflictException.class,
                () -> executor.execute(command(), () -> {
                    calls.incrementAndGet();
                    return new ReversalResult("RV-NEW");
                }, r -> "x"));

        assertEquals("IDEM_HASH_MISMATCH", ex.getCode());
        assertEquals("幂等键已被不同请求参数占用", ex.getMessage());
        assertEquals(0, calls.get());
        verify(mapper, never()).takeoverRecord(anyString(), anyString(), anyString(), any(), any(), any(), any(),
                any());
        verify(mapper, never()).markCompleted(anyString(), anyString(), anyString(), any());
        verify(mapper, never()).markFailed(anyString(), anyString(), anyString(), any());
    }

    @Test
    void rereadAfterFailedAcquireWithDifferentRequestHashIsRejected()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        when(mapper.findByKey(KEY)).thenReturn(
                record("COMPLETED", HASH_A, "SUCCESS", "first", NOW.plusSeconds(LEASE_SECONDS)),
                record("COMPLETED", HASH_B, "SUCCESS", "second", NOW.plusSeconds(LEASE_SECONDS)));

        IdempotencyConflictException ex = assertThrows(IdempotencyConflictException.class,
                () -> executor.execute(command(), () -> new ReversalResult("RV-NEW"), r -> "x"));

        assertEquals("IDEM_HASH_MISMATCH", ex.getCode());
        assertEquals("幂等键已被不同请求参数占用", ex.getMessage());
    }

    @Test
    void activeInProgressLeaseRejectsDuplicateSubmission()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        IdempotencyRecord active = record("IN_PROGRESS", HASH_A, null, null, NOW.plusSeconds(30));
        when(mapper.findByKey(KEY)).thenReturn(active);
        AtomicInteger calls = new AtomicInteger();

        IdempotencyConflictException ex = assertThrows(IdempotencyConflictException.class,
                () -> executor.execute(command(), () -> {
                    calls.incrementAndGet();
                    return new ReversalResult("RV-NEW");
                }, r -> "x"));

        assertEquals("BIZ_PROCESSING", ex.getCode());
        assertEquals("相同单据正在处理中，请勿重复提交", ex.getMessage());
        assertEquals(0, calls.get());
        verify(mapper, never()).takeoverRecord(anyString(), anyString(), anyString(), any(), any(), any(), any(),
                any());
        verify(mapper, never()).markCompleted(anyString(), anyString(), anyString(), any());
        verify(mapper, never()).markFailed(anyString(), anyString(), anyString(), any());
    }

    @Test
    void failedRecordWithSameHashIsTakenOverAndExecuted()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        when(mapper.findByKey(KEY)).thenReturn(
                record("FAILED", HASH_A, "BIZ_ERROR", "previous failure", NOW.plusSeconds(LEASE_SECONDS)));
        when(mapper.takeoverRecord(KEY, HASH_A, "FAILED", NOW, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW)).thenReturn(1);

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(),
                () -> new ReversalResult("RV-2"), r -> "reversalDocNo=" + r.reversalDocNo());

        assertFalse(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("SUCCESS", result.responseCode());
        assertEquals("reversalDocNo=RV-2", result.responseSummary());
        assertEquals("RV-2", result.data().reversalDocNo());
        verify(mapper).takeoverRecord(KEY, HASH_A, "FAILED", NOW, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW);
        verify(mapper).markCompleted(KEY, "SUCCESS", "reversalDocNo=RV-2", NOW);
        verify(mapper, never()).markFailed(anyString(), anyString(), anyString(), any());
    }

    @Test
    void expiredInProgressLeaseWithSameHashIsTakenOverAndExecuted()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        when(mapper.findByKey(KEY)).thenReturn(
                record("IN_PROGRESS", HASH_A, null, null, NOW.minusSeconds(1)));
        when(mapper.takeoverRecord(KEY, HASH_A, "IN_PROGRESS", NOW, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW)).thenReturn(1);

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(),
                () -> new ReversalResult("RV-3"), r -> "reversalDocNo=" + r.reversalDocNo());

        assertFalse(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("RV-3", result.data().reversalDocNo());
        verify(mapper).takeoverRecord(KEY, HASH_A, "IN_PROGRESS", NOW, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW);
        verify(mapper).markCompleted(KEY, "SUCCESS", "reversalDocNo=RV-3", NOW);
    }

    @Test
    void leaseExpiringExactlyAtNowIsConsideredExpired()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        when(mapper.findByKey(KEY)).thenReturn(record("IN_PROGRESS", HASH_A, null, null, NOW));
        when(mapper.takeoverRecord(KEY, HASH_A, "IN_PROGRESS", NOW, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW)).thenReturn(1);

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(),
                () -> new ReversalResult("RV-4"), r -> "reversalDocNo=RV-4");

        assertFalse(result.replayed());
        verify(mapper).takeoverRecord(KEY, HASH_A, "IN_PROGRESS", NOW, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 42L, NOW);
    }

    @Test
    void failedTakeoverRereadsAndReportsRetryWhenStillFailed()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        IdempotencyRecord failed = record("FAILED", HASH_A, "BIZ_ERROR", "previous failure",
                NOW.plusSeconds(LEASE_SECONDS));
        when(mapper.findByKey(KEY)).thenReturn(failed);
        when(mapper.takeoverRecord(anyString(), anyString(), anyString(), any(), any(), any(), any(), any()))
                .thenReturn(0);

        IdempotencyConflictException ex = assertThrows(IdempotencyConflictException.class,
                () -> executor.execute(command(), () -> new ReversalResult("RV-NEW"), r -> "x"));

        assertEquals("IDEM_TAKEOVER_FAILED", ex.getCode());
        assertEquals("未能接管幂等租约，请稍后重试", ex.getMessage());
        verify(mapper, never()).markCompleted(anyString(), anyString(), anyString(), any());
        verify(mapper, never()).markFailed(anyString(), anyString(), anyString(), any());
    }

    @Test
    void failedTakeoverRereadsCompletedRecordAndReplays()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        IdempotencyRecord failed = record("FAILED", HASH_A, "BIZ_ERROR", "previous failure",
                NOW.plusSeconds(LEASE_SECONDS));
        IdempotencyRecord completed = record("COMPLETED", HASH_A, "SUCCESS", "reversalDocNo=RV-5",
                NOW.plusSeconds(LEASE_SECONDS));
        when(mapper.findByKey(KEY)).thenReturn(failed, completed);
        when(mapper.takeoverRecord(anyString(), anyString(), anyString(), any(), any(), any(), any(), any()))
                .thenReturn(0);
        AtomicInteger calls = new AtomicInteger();

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(), () -> {
            calls.incrementAndGet();
            return new ReversalResult("RV-NEW");
        }, r -> "x");

        assertTrue(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("reversalDocNo=RV-5", result.responseSummary());
        assertNull(result.data());
        assertEquals(0, calls.get());
    }

    @Test
    void failedTakeoverRereadsNewActiveLeaseAndReportsProcessing()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        IdempotencyRecord expired = record("IN_PROGRESS", HASH_A, null, null, NOW.minusSeconds(1));
        IdempotencyRecord renewed = record("IN_PROGRESS", HASH_A, null, null, NOW.plusSeconds(60));
        when(mapper.findByKey(KEY)).thenReturn(expired, renewed);
        when(mapper.takeoverRecord(anyString(), anyString(), anyString(), any(), any(), any(), any(), any()))
                .thenReturn(0);

        IdempotencyConflictException ex = assertThrows(IdempotencyConflictException.class,
                () -> executor.execute(command(), () -> new ReversalResult("RV-NEW"), r -> "x"));

        assertEquals("BIZ_PROCESSING", ex.getCode());
        assertEquals("相同单据正在处理中，请勿重复提交", ex.getMessage());
    }

    @Test
    void missingRecordAfterDuplicateInsertReportsRetry()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("duplicate"));
        when(mapper.findByKey(KEY)).thenReturn(null);

        IdempotencyConflictException ex = assertThrows(IdempotencyConflictException.class,
                () -> executor.execute(command(), () -> new ReversalResult("RV-NEW"), r -> "x"));

        assertEquals("IDEM_RETRY", ex.getCode());
        assertEquals("幂等状态瞬时变更，请稍后重试", ex.getMessage());
    }

    @Test
    void businessFailureMarksFailedAndRethrowsOriginalException()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);
        IllegalStateException boom = new IllegalStateException("库存不足");

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> executor.execute(command(), () -> {
                    throw boom;
                }, r -> "x"));

        assertSame(boom, thrown);
        verify(mapper).markFailed(KEY, "BIZ_ERROR", "库存不足", NOW);
        verify(mapper, never()).markCompleted(anyString(), anyString(), anyString(), any());
    }

    @Test
    void businessFailureWithoutMessageUsesExceptionSimpleName()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);
        IllegalStateException boom = new IllegalStateException();

        assertThrows(IllegalStateException.class, () -> executor.execute(command(), () -> {
            throw boom;
        }, r -> "x"));

        verify(mapper).markFailed(KEY, "BIZ_ERROR", "IllegalStateException", NOW);
    }

    @Test
    void failureMessageIsTruncatedTo500Characters()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);
        String longMessage = "e".repeat(600);

        assertThrows(IllegalStateException.class, () -> executor.execute(command(), () -> {
            throw new IllegalStateException(longMessage);
        }, r -> "x"));

        verify(mapper).markFailed(KEY, "BIZ_ERROR", "e".repeat(500), NOW);
    }

    @Test
    void summaryFromExtractorIsTruncatedTo500Characters()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);
        String longSummary = "s".repeat(600);

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(),
                () -> new ReversalResult("RV-6"), r -> longSummary);

        assertEquals("s".repeat(500), result.responseSummary());
        verify(mapper).markCompleted(KEY, "SUCCESS", "s".repeat(500), NOW);
    }

    @Test
    void missingExtractorFallsBackToOk()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(),
                () -> new ReversalResult("RV-7"), null);

        assertEquals("OK", result.responseSummary());
        verify(mapper).markCompleted(KEY, "SUCCESS", "OK", NOW);
    }

    @Test
    void extractorReturningNullKeepsNullSummary()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command(),
                () -> new ReversalResult("RV-8"), r -> null);

        assertNull(result.responseSummary());
        verify(mapper).markCompleted(KEY, "SUCCESS", null, NOW);
    }

    @Test
    void markCompletedFailureMarksFailedAndRethrows()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);
        when(mapper.markCompleted(KEY, "SUCCESS", "done", NOW)).thenThrow(new IllegalStateException("写回失败"));

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> executor.execute(command(), () -> new ReversalResult("RV-9"), r -> "done"));

        assertEquals("写回失败", thrown.getMessage());
        verify(mapper).markFailed(KEY, "BIZ_ERROR", "写回失败", NOW);
    }

    @Test
    void markFailedFailureIsLoggedAndOriginalBusinessExceptionStillThrown()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenReturn(1);
        when(mapper.markFailed(KEY, "BIZ_ERROR", "biz boom", NOW))
                .thenThrow(new IllegalStateException("db down"));
        IllegalStateException biz = new IllegalStateException("biz boom");

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> executor.execute(command(), () -> {
                    throw biz;
                }, r -> "x"));

        assertSame(biz, thrown);
        verify(mapper).markFailed(KEY, "BIZ_ERROR", "biz boom", NOW);
    }

    @Test
    void nullBizIdAndOperatorIdAreNormalizedToZero()
    {
        IdempotencyCommand command = new IdempotencyCommand(KEY, BIZ_TYPE, null, HASH_A, null,
                LEASE_SECONDS, TTL_SECONDS);
        when(mapper.insertInProgress(KEY, BIZ_TYPE, 0L, HASH_A, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 0L, NOW)).thenReturn(1);

        IdempotencyExecutionResult<ReversalResult> result = executor.execute(command,
                () -> new ReversalResult("RV-10"), r -> "ok");

        assertEquals("RV-10", result.data().reversalDocNo());
        verify(mapper).insertInProgress(KEY, BIZ_TYPE, 0L, HASH_A, NOW.plusSeconds(LEASE_SECONDS),
                NOW.plusSeconds(TTL_SECONDS), 0L, NOW);
    }

    @Test
    void validatesCommandArgumentsBeforeTouchingMapper()
    {
        Supplier<ReversalResult> action = () -> new ReversalResult("RV");
        Function<ReversalResult, String> extractor = r -> "ok";

        NullPointerException nullCommand = assertThrows(NullPointerException.class,
                () -> executor.execute(null, action, extractor));
        assertEquals("IdempotencyCommand 不能为空", nullCommand.getMessage());

        IdempotencyCommand blankKey = new IdempotencyCommand(" ", BIZ_TYPE, 1001L, HASH_A, 42L,
                LEASE_SECONDS, TTL_SECONDS);
        IllegalArgumentException keyError = assertThrows(IllegalArgumentException.class,
                () -> executor.execute(blankKey, action, extractor));
        assertEquals("idemKey 不能为空", keyError.getMessage());

        IdempotencyCommand blankHash = new IdempotencyCommand(KEY, BIZ_TYPE, 1001L, "  ", 42L,
                LEASE_SECONDS, TTL_SECONDS);
        IllegalArgumentException hashError = assertThrows(IllegalArgumentException.class,
                () -> executor.execute(blankHash, action, extractor));
        assertEquals("requestHash 不能为空", hashError.getMessage());

        IdempotencyCommand blankBizType = new IdempotencyCommand(KEY, " ", 1001L, HASH_A, 42L,
                LEASE_SECONDS, TTL_SECONDS);
        IllegalArgumentException bizTypeError = assertThrows(IllegalArgumentException.class,
                () -> executor.execute(blankBizType, action, extractor));
        assertEquals("bizType 不能为空", bizTypeError.getMessage());

        IdempotencyCommand zeroLease = new IdempotencyCommand(KEY, BIZ_TYPE, 1001L, HASH_A, 42L,
                0L, TTL_SECONDS);
        IllegalArgumentException leaseError = assertThrows(IllegalArgumentException.class,
                () -> executor.execute(zeroLease, action, extractor));
        assertEquals("leaseSeconds 与 ttlSeconds 必须大于 0", leaseError.getMessage());

        IdempotencyCommand negativeTtl = new IdempotencyCommand(KEY, BIZ_TYPE, 1001L, HASH_A, 42L,
                LEASE_SECONDS, -1L);
        IllegalArgumentException ttlError = assertThrows(IllegalArgumentException.class,
                () -> executor.execute(negativeTtl, action, extractor));
        assertEquals("leaseSeconds 与 ttlSeconds 必须大于 0", ttlError.getMessage());

        verify(mapper, never()).insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(),
                any());
    }

    private static IdempotencyCommand command()
    {
        return new IdempotencyCommand(KEY, BIZ_TYPE, 1001L, HASH_A, 42L, LEASE_SECONDS, TTL_SECONDS);
    }

    private static IdempotencyRecord record(String status, String requestHash, String responseCode,
            String responseSummary, Instant lockedUntil)
    {
        return new IdempotencyRecord(KEY, BIZ_TYPE, 1001L, requestHash, status, responseCode,
                responseSummary, lockedUntil, NOW.plusSeconds(TTL_SECONDS));
    }

    private record ReversalResult(String reversalDocNo)
    {
    }
}
