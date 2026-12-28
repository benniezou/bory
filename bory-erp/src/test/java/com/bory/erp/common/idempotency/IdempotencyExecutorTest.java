package com.bory.erp.common.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

@ExtendWith(MockitoExtension.class)
class IdempotencyExecutorTest {

    @Mock
    private IdempotencyRecordMapper mapper;

    private Clock fixedClock;
    private Instant now;
    private IdempotencyExecutor executor;

    @BeforeEach
    void setUp() {
        now = Instant.parse("2026-12-27T12:00:00Z");
        fixedClock = Clock.fixed(now, ZoneOffset.UTC);
        // 使用 spy 模拟 Spring 代理下 @Transactional(REQUIRES_NEW) 自调用行为
        executor = spy(new IdempotencyExecutor(mapper, fixedClock));
    }

    @Test
    void execute_whenFirstAcquire_shouldRunActionAndMarkCompleted() {
        IdempotencyCommand cmd = new IdempotencyCommand(
                "REVERSE:RECEIPT:1001:v1",
                "RECEIPT_REVERSE",
                1001L,
                "hash-1",
                9L,
                120L,
                604800L
        );
        when(mapper.insertInProgress(
                eq(cmd.idemKey()),
                eq(cmd.bizType()),
                eq(cmd.bizId()),
                eq(cmd.requestHash()),
                eq(now.plusSeconds(120L)),
                eq(now.plusSeconds(604800L)),
                eq(cmd.operatorId()),
                eq(now)
        )).thenReturn(1);

        AtomicInteger runs = new AtomicInteger();
        IdempotencyExecutionResult<String> result = executor.execute(
                cmd,
                () -> {
                    runs.incrementAndGet();
                    return "REV-1001";
                },
                docNo -> "docNo=" + docNo
        );

        assertFalse(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("REV-1001", result.data());
        assertEquals(1, runs.get());
        verify(mapper).markCompleted(cmd.idemKey(), "SUCCESS", "docNo=REV-1001", now);
        verify(mapper, never()).markFailed(any(), any(), any(), any());
    }

    @Test
    void execute_whenAlreadyCompleted_shouldReplayWithoutRunningAction() {
        IdempotencyCommand cmd = new IdempotencyCommand(
                "REVERSE:RECEIPT:1001:v1",
                "RECEIPT_REVERSE",
                1001L,
                "hash-1",
                9L,
                120L,
                604800L
        );
        IdempotencyRecord completed = new IdempotencyRecord(
                cmd.idemKey(),
                cmd.bizType(),
                cmd.bizId(),
                "hash-1",
                "COMPLETED",
                "SUCCESS",
                "docNo=REV-1001",
                now.plusSeconds(120L),
                now.plusSeconds(604800L)
        );
        when(mapper.insertInProgress(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("dup"));
        when(mapper.findByKey(cmd.idemKey())).thenReturn(completed);

        AtomicInteger runs = new AtomicInteger();
        IdempotencyExecutionResult<String> result = executor.execute(
                cmd,
                () -> {
                    runs.incrementAndGet();
                    return "REV-NEW";
                },
                docNo -> "docNo=" + docNo
        );

        assertTrue(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("docNo=REV-1001", result.responseSummary());
        assertNull(result.data());
        assertEquals(0, runs.get());
        verify(mapper, never()).markCompleted(any(), any(), any(), any());
    }

    @Test
    void execute_whenBusinessThrows_shouldReleaseAsFailedAndRethrow() {
        IdempotencyCommand cmd = new IdempotencyCommand(
                "REVERSE:RECEIPT:1002:v1",
                "RECEIPT_REVERSE",
                1002L,
                "hash-2",
                9L,
                120L,
                604800L
        );
        when(mapper.insertInProgress(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> executor.execute(
                        cmd,
                        () -> {
                            throw new IllegalStateException("余额不足，红冲回滚");
                        },
                        Object::toString
                )
        );

        assertEquals("余额不足，红冲回滚", ex.getMessage());
        verify(mapper).markFailed(cmd.idemKey(), "BIZ_ERROR", "余额不足，红冲回滚", now);
        verify(mapper, never()).markCompleted(any(), any(), any(), any());
    }

    @Test
    void execute_whenHashMismatchOnDuplicateKey_shouldThrowConflict() {
        IdempotencyCommand cmd = new IdempotencyCommand(
                "REVERSE:RECEIPT:1003:v1",
                "RECEIPT_REVERSE",
                1003L,
                "hash-new",
                9L,
                120L,
                604800L
        );
        IdempotencyRecord existing = new IdempotencyRecord(
                cmd.idemKey(),
                cmd.bizType(),
                cmd.bizId(),
                "hash-old",
                "COMPLETED",
                "SUCCESS",
                "docNo=REV-1003",
                now.plusSeconds(120L),
                now.plusSeconds(604800L)
        );
        when(mapper.insertInProgress(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("dup"));
        when(mapper.findByKey(cmd.idemKey())).thenReturn(existing);

        IdempotencyConflictException ex = assertThrows(
                IdempotencyConflictException.class,
                () -> executor.execute(cmd, () -> "SHOULD_NOT_RUN", Object::toString)
        );

        assertEquals("IDEM_HASH_MISMATCH", ex.getCode());
    }

    @Test
    void execute_whenLeaseExpired_shouldTakeOverAndComplete() {
        IdempotencyCommand cmd = new IdempotencyCommand(
                "REVERSE:RECEIPT:1004:v1",
                "RECEIPT_REVERSE",
                1004L,
                "hash-4",
                9L,
                120L,
                604800L
        );
        IdempotencyRecord expired = new IdempotencyRecord(
                cmd.idemKey(),
                cmd.bizType(),
                cmd.bizId(),
                "hash-4",
                "IN_PROGRESS",
                null,
                null,
                now.minusSeconds(1L),
                now.plusSeconds(604800L)
        );
        when(mapper.insertInProgress(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new DuplicateKeyException("dup"));
        when(mapper.findByKey(cmd.idemKey())).thenReturn(expired);
        when(mapper.takeoverRecord(
                eq(cmd.idemKey()),
                eq("hash-4"),
                eq("IN_PROGRESS"),
                eq(now),
                eq(now.plusSeconds(120L)),
                eq(now.plusSeconds(604800L)),
                eq(9L),
                eq(now)
        )).thenReturn(1);

        IdempotencyExecutionResult<String> result = executor.execute(
                cmd,
                () -> "REV-1004",
                docNo -> "docNo=" + docNo
        );

        assertFalse(result.replayed());
        assertEquals("REV-1004", result.data());
        verify(mapper).markCompleted(cmd.idemKey(), "SUCCESS", "docNo=REV-1004", now);
    }
}
