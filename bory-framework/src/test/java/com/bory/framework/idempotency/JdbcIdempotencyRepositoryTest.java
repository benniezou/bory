package com.bory.framework.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * erp_idempotency_record JDBC 仓储：主键占坑、同摘要租约接管、FAILED 回收、令牌完成条件与分批清理。
 */
class JdbcIdempotencyRepositoryTest
{
    private static final long NOW = 1_700_000_000_000L;

    private static final long LOCK_TTL = 120_000L;

    private static final long RESULT_TTL = 7L * 24 * 3600 * 1000;

    private JdbcTemplate jdbcTemplate;

    private JdbcIdempotencyRepository repository;

    @BeforeEach
    void setUp()
    {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:idem_" + UUID.randomUUID().toString().replace("-", "")
                        + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa", "");
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("""
                CREATE TABLE erp_idempotency_record
                (
                    idem_key         VARCHAR(128) NOT NULL,
                    biz_type         VARCHAR(32)  NOT NULL,
                    biz_id           BIGINT       NOT NULL,
                    request_hash     VARCHAR(64)  NOT NULL,
                    status           VARCHAR(16)  NOT NULL,
                    token            VARCHAR(64)  NOT NULL,
                    http_status      INT,
                    response_code    VARCHAR(32),
                    response_summary VARCHAR(512),
                    response_json    CLOB,
                    locked_until     TIMESTAMP    NOT NULL,
                    expires_at       TIMESTAMP    NOT NULL,
                    created_by       BIGINT       NOT NULL,
                    created_time     TIMESTAMP    NOT NULL,
                    updated_time     TIMESTAMP    NOT NULL,
                    CONSTRAINT pk_erp_idem_record PRIMARY KEY (idem_key)
                )
                """);
        repository = new JdbcIdempotencyRepository(jdbcTemplate);
    }

    @Test
    void tryStartInsertsAndRejectsActiveDuplicateButReclaimsExpiredLeaseWithSameHash()
    {
        IdempotencyRecord first = inProgress("token-1", "hash-a", NOW);
        assertTrue(repository.tryStart("idem-1", first, NOW));
        assertFalse(repository.tryStart("idem-1", inProgress("token-2", "hash-a", NOW), NOW));

        IdempotencyRecord active = repository.findActive("idem-1", NOW);
        assertNotNull(active);
        assertTrue(active.isInProgress());
        assertEquals("token-1", active.token());
        assertEquals("hash-a", active.requestHash());
        assertEquals("RECEIPT_REVERSE", active.bizType());
        assertEquals(1001L, active.bizId());
        assertEquals(42L, active.createdBy());
        assertEquals(NOW + LOCK_TTL, active.lockedUntilEpochMs());
        assertEquals(NOW + RESULT_TTL, active.expiresAtEpochMs());

        long leaseExpired = NOW + LOCK_TTL;
        assertFalse(repository.tryStart("idem-1", inProgress("token-wrong", "hash-b", leaseExpired),
                leaseExpired), "租约过期但请求摘要不同不得接管");
        assertEquals("token-1", repository.findActive("idem-1", leaseExpired).token());

        assertTrue(repository.tryStart("idem-1", inProgress("token-2", "hash-a", leaseExpired), leaseExpired));
        IdempotencyRecord reclaimed = repository.findActive("idem-1", leaseExpired);
        assertEquals("token-2", reclaimed.token());
        assertEquals(leaseExpired + LOCK_TTL, reclaimed.lockedUntilEpochMs());
        assertEquals(leaseExpired + RESULT_TTL, reclaimed.expiresAtEpochMs());
    }

    @Test
    void findActiveIgnoresRetentionExpiredRowsAndTryStartReplacesExpiredRow()
    {
        assertTrue(repository.tryStart("idem-expired", inProgress("token-1", "hash-a", NOW), NOW));
        long retentionExpired = NOW + RESULT_TTL;
        assertNull(repository.findActive("idem-expired", retentionExpired));

        assertTrue(repository.tryStart("idem-expired", inProgress("token-2", "hash-a", retentionExpired),
                retentionExpired));
        IdempotencyRecord replaced = repository.findActive("idem-expired", retentionExpired);
        assertNotNull(replaced);
        assertEquals("token-2", replaced.token());
        assertEquals(retentionExpired + RESULT_TTL, replaced.expiresAtEpochMs());
    }

    @Test
    void markCompletedRequiresOwnedInProgressWithActiveLease()
    {
        assertTrue(repository.tryStart("idem-complete", inProgress("token-1", "hash-a", NOW), NOW));
        IdempotencyRecord completed = IdempotencyRecord
                .completed("token-1", "hash-a", 200, "{\"code\":200,\"msg\":\"ok\"}", NOW + 1000L)
                .scheduledAt(NOW + 1000L, NOW + RESULT_TTL, NOW + 1000L)
                .completedAt(NOW + 1000L, NOW + 1000L + RESULT_TTL, 200, "200", "ok",
                        "{\"code\":200,\"msg\":\"ok\"}");

        assertFalse(repository.markCompleted("idem-complete", "token-other", completed, NOW + 1000L));
        assertFalse(repository.markCompleted("idem-complete", "token-1", completed, NOW + LOCK_TTL),
                "租约到期后不得再回写完成态");
        assertTrue(repository.markCompleted("idem-complete", "token-1", completed, NOW + 1000L));

        IdempotencyRecord stored = repository.findActive("idem-complete", NOW + 1000L);
        assertNotNull(stored);
        assertTrue(stored.isCompleted());
        assertEquals("token-1", stored.token());
        assertEquals("hash-a", stored.requestHash());
        assertEquals(Integer.valueOf(200), stored.httpStatus());
        assertEquals("200", stored.responseCode());
        assertEquals("ok", stored.responseSummary());
        assertEquals("{\"code\":200,\"msg\":\"ok\"}", stored.responseJson());
        assertEquals(NOW + 1000L + RESULT_TTL, stored.expiresAtEpochMs());
        assertFalse(repository.markCompleted("idem-complete", "token-1", completed, NOW + 1000L));
    }

    @Test
    void releaseMarksOwnedInProgressAsFailedReleased()
    {
        assertTrue(repository.tryStart("idem-release", inProgress("token-1", "hash-a", NOW), NOW));
        assertFalse(repository.releaseIfInProgress("idem-release", "token-other", NOW + 10L));
        assertTrue(repository.releaseIfInProgress("idem-release", "token-1", NOW + 10L));
        assertFalse(repository.releaseIfInProgress("idem-release", "token-1", NOW + 10L));

        IdempotencyRecord failed = repository.findActive("idem-release", NOW + 10L);
        assertNotNull(failed);
        assertTrue(failed.isFailed());
        assertEquals(IdempotencyRecord.CODE_RELEASED, failed.responseCode());
        assertTrue(failed.lockedUntilEpochMs() <= NOW + 10L);

        assertFalse(repository.tryStart("idem-release", inProgress("token-2", "hash-b", NOW + 20L), NOW + 20L));
        assertTrue(repository.tryStart("idem-release", inProgress("token-2", "hash-a", NOW + 20L), NOW + 20L));
    }

    @Test
    void reclaimExpiredLeasesOnlyTouchesInProgressLeases()
    {
        assertTrue(repository.tryStart("idem-zombie", inProgress("token-1", "hash-a", NOW), NOW));
        assertTrue(repository.tryStart("idem-fresh", inProgress("token-2", "hash-a", NOW), NOW));
        jdbcTemplate.update("UPDATE erp_idempotency_record SET locked_until = ? WHERE idem_key = ?",
                timestamp(NOW + LOCK_TTL + 10_000L), "idem-fresh");

        int reclaimed = repository.reclaimExpiredLeases(NOW + LOCK_TTL);

        assertEquals(1, reclaimed);
        IdempotencyRecord zombie = repository.findActive("idem-zombie", NOW + LOCK_TTL);
        assertTrue(zombie.isFailed());
        assertEquals(IdempotencyRecord.CODE_LEASE_EXPIRED, zombie.responseCode());
        assertTrue(repository.findActive("idem-fresh", NOW + LOCK_TTL).isInProgress());
    }

    @Test
    void deleteExpiredTerminalBatchesDeleteAllExpiredTerminalRowsOnly()
    {
        for (int i = 0; i < 1001; i++)
        {
            jdbcTemplate.update("""
                    INSERT INTO erp_idempotency_record
                    (idem_key, biz_type, biz_id, request_hash, status, token, http_status, response_code,
                     response_summary, response_json, locked_until, expires_at, created_by, created_time, updated_time)
                    VALUES (?, 'RECEIPT_REVERSE', 1001, 'hash', 'COMPLETED', 'token', 200, '200', 'ok', '{}', ?, ?, 42, ?, ?)
                    """,
                    "expired-completed-" + i, timestamp(NOW), timestamp(NOW - 1000L), timestamp(NOW), timestamp(NOW));
        }
        jdbcTemplate.update("""
                INSERT INTO erp_idempotency_record
                (idem_key, biz_type, biz_id, request_hash, status, token, http_status, response_code,
                 response_summary, response_json, locked_until, expires_at, created_by, created_time, updated_time)
                VALUES ('expired-failed', 'X', 1, 'h', 'FAILED', 't', NULL, 'LEASE_EXPIRED', NULL, NULL, ?, ?, 1, ?, ?)
                """, timestamp(NOW), timestamp(NOW - 500L), timestamp(NOW), timestamp(NOW));
        jdbcTemplate.update("""
                INSERT INTO erp_idempotency_record
                (idem_key, biz_type, biz_id, request_hash, status, token, http_status, response_code,
                 response_summary, response_json, locked_until, expires_at, created_by, created_time, updated_time)
                VALUES ('expired-in-progress', 'X', 1, 'h', 'IN_PROGRESS', 't', NULL, NULL, NULL, NULL, ?, ?, 1, ?, ?)
                """, timestamp(NOW + LOCK_TTL), timestamp(NOW - 500L), timestamp(NOW), timestamp(NOW));
        jdbcTemplate.update("""
                INSERT INTO erp_idempotency_record
                (idem_key, biz_type, biz_id, request_hash, status, token, http_status, response_code,
                 response_summary, response_json, locked_until, expires_at, created_by, created_time, updated_time)
                VALUES ('active-completed', 'X', 1, 'h', 'COMPLETED', 't', 200, '200', 'ok', '{}', ?, ?, 1, ?, ?)
                """, timestamp(NOW), timestamp(NOW + RESULT_TTL), timestamp(NOW), timestamp(NOW));

        int first = repository.deleteExpiredTerminal(NOW, 1000);
        int second = repository.deleteExpiredTerminal(NOW, 1000);
        int third = repository.deleteExpiredTerminal(NOW, 1000);

        assertEquals(1000, first);
        assertEquals(2, second);
        assertEquals(0, third);
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key LIKE 'expired-%' "
                        + "AND status IN ('COMPLETED', 'FAILED')", Integer.class));
        assertNull(repository.findActive("expired-in-progress", NOW));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key = 'expired-in-progress'",
                Integer.class));
        assertNotNull(repository.findActive("active-completed", NOW));

        assertEquals(0, repository.reclaimExpiredLeases(NOW));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key = 'expired-in-progress' "
                        + "AND status = 'IN_PROGRESS'", Integer.class));
    }

    private static IdempotencyRecord inProgress(String token, String requestHash, long now)
    {
        return IdempotencyRecord.inProgress(token, requestHash, "RECEIPT_REVERSE", 1001L, 42L, now)
                .scheduledAt(now + LOCK_TTL, now + RESULT_TTL, now);
    }

    private static Timestamp timestamp(long epochMs)
    {
        return Timestamp.from(Instant.ofEpochMilli(epochMs));
    }
}
