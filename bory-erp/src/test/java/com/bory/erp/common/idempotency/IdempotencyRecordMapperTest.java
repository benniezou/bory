package com.bory.erp.common.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.time.Instant;
import java.util.UUID;

import javax.sql.DataSource;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * IdempotencyRecordMapper XML SQL 与 erp_idempotency_record 表结构契约（H2 MySQL 模式真实执行）。
 */
class IdempotencyRecordMapperTest
{
    private static final String RESOURCE = "mapper/common/IdempotencyRecordMapper.xml";

    private static final Instant T0 = Instant.parse("2026-12-28T02:00:00Z");

    private static final Instant LOCKED = T0.plusSeconds(120);

    private static final Instant EXPIRES = T0.plusSeconds(7L * 86400L);

    private static final String KEY = "REVERSE:RECEIPT:1001:v3";

    private static final String BIZ_TYPE = "RECEIPT_REVERSE";

    private static final String HASH_A = "hash-a";

    private SqlSessionFactory factory;

    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() throws Exception
    {
        String url = "jdbc:h2:mem:erp_idem_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        DataSource dataSource = new DriverManagerDataSource(url, "sa", "");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                CREATE TABLE erp_idempotency_record
                (
                    idem_key         VARCHAR(128) NOT NULL,
                    biz_type         VARCHAR(32)  NOT NULL,
                    biz_id           BIGINT       NOT NULL DEFAULT 0,
                    request_hash     VARCHAR(64)  NOT NULL,
                    status           VARCHAR(16)  NOT NULL,
                    token            VARCHAR(64)  NOT NULL,
                    http_status      INT,
                    response_code    VARCHAR(32),
                    response_summary VARCHAR(512),
                    response_json    CLOB,
                    locked_until     TIMESTAMP    NOT NULL,
                    expires_at       TIMESTAMP    NOT NULL,
                    created_by       BIGINT       NOT NULL DEFAULT 0,
                    created_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT pk_erp_idem_record PRIMARY KEY (idem_key),
                    CONSTRAINT ck_erp_idem_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'FAILED'))
                )
                """);

        Configuration configuration = new Configuration();
        configuration.setEnvironment(new Environment("idem-mapper-test", new JdbcTransactionFactory(),
                new UnpooledDataSource("org.h2.Driver", url, "sa", "")));
        configuration.setMapUnderscoreToCamelCase(true);
        try (InputStream input = Resources.getResourceAsStream(RESOURCE))
        {
            new XMLMapperBuilder(input, configuration, RESOURCE, configuration.getSqlFragments()).parse();
        }
        factory = new SqlSessionFactoryBuilder().build(configuration);
    }

    @Test
    void insertInProgressPersistsLeaseWithEmptyTokenAndFindByKeyMapsAllFields()
    {
        try (SqlSession session = factory.openSession(true))
        {
            int changed = mapper(session).insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, LOCKED, EXPIRES, 42L, T0);
            assertEquals(1, changed);
        }

        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord record = mapper(session).findByKey(KEY);
            assertNotNull(record);
            assertEquals(KEY, record.idemKey());
            assertEquals(BIZ_TYPE, record.bizType());
            assertEquals(1001L, record.bizId());
            assertEquals(HASH_A, record.requestHash());
            assertEquals("IN_PROGRESS", record.status());
            assertNull(record.responseCode());
            assertNull(record.responseSummary());
            assertEquals(LOCKED, record.lockedUntil());
            assertEquals(EXPIRES, record.expiresAt());
        }

        assertEquals("", jdbc.queryForObject(
                "SELECT token FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key = ? "
                        + "AND http_status IS NULL AND response_json IS NULL",
                Integer.class, KEY));
        assertEquals(42L, jdbc.queryForObject(
                "SELECT created_by FROM erp_idempotency_record WHERE idem_key = ?", Long.class, KEY));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key = ? "
                        + "AND created_time = updated_time",
                Integer.class, KEY));
    }

    @Test
    void insertInProgressNormalizesNullBizIdAndOperatorIdToZero()
    {
        try (SqlSession session = factory.openSession(true))
        {
            assertEquals(1, mapper(session).insertInProgress(KEY, BIZ_TYPE, null, HASH_A, LOCKED, EXPIRES, null, T0));
        }
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord record = mapper(session).findByKey(KEY);
            assertNotNull(record);
            assertEquals(0L, record.bizId());
        }
        assertEquals(0L, jdbc.queryForObject(
                "SELECT created_by FROM erp_idempotency_record WHERE idem_key = ?", Long.class, KEY));
    }

    @Test
    void duplicatePrimaryKeyInsertFailsWithoutOverwritingExistingRecord()
    {
        try (SqlSession session = factory.openSession(true))
        {
            assertEquals(1, mapper(session).insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, LOCKED, EXPIRES, 42L, T0));
        }

        RuntimeException failure = assertThrows(RuntimeException.class, () -> {
            try (SqlSession session = factory.openSession(true))
            {
                mapper(session).insertInProgress(KEY, BIZ_TYPE, 2002L, "hash-other", LOCKED, EXPIRES, 99L, T0);
            }
        });
        assertNotNull(failure);

        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord record = mapper(session).findByKey(KEY);
            assertNotNull(record);
            assertEquals(1001L, record.bizId());
            assertEquals(HASH_A, record.requestHash());
            assertEquals("IN_PROGRESS", record.status());
        }
        assertEquals(42L, jdbc.queryForObject(
                "SELECT created_by FROM erp_idempotency_record WHERE idem_key = ?", Long.class, KEY));
    }

    @Test
    void findByKeyReturnsNullForMissingKey()
    {
        try (SqlSession session = factory.openSession(true))
        {
            assertNull(mapper(session).findByKey("missing-key"));
        }
    }

    @Test
    void takeoverRecordOnlyAcceptsFailedWithMatchingHashAndResetsAttemptState()
    {
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecordMapper mapper = mapper(session);
            assertEquals(1, mapper.insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, LOCKED, EXPIRES, 42L, T0));
            assertEquals(1, mapper.markFailed(KEY, "BIZ_ERROR", "previous failure", T0.plusSeconds(10)));
        }

        Instant newLock = T0.plusSeconds(300);
        Instant newExpire = T0.plusSeconds(8L * 86400L);
        Instant takeoverAt = T0.plusSeconds(20);
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecordMapper mapper = mapper(session);
            assertEquals(0, mapper.takeoverRecord(KEY, "wrong-hash", "FAILED", takeoverAt, newLock, newExpire, 99L,
                    takeoverAt));
            assertEquals(0, mapper.takeoverRecord(KEY, HASH_A, "IN_PROGRESS", takeoverAt, newLock, newExpire, 99L,
                    takeoverAt));
            assertEquals(0, mapper.takeoverRecord(KEY, HASH_A, "COMPLETED", takeoverAt, newLock, newExpire, 99L,
                    takeoverAt));
            assertEquals(1, mapper.takeoverRecord(KEY, HASH_A, "FAILED", takeoverAt, newLock, newExpire, 99L,
                    takeoverAt));
            assertEquals(0, mapper.takeoverRecord(KEY, HASH_A, "FAILED", takeoverAt.plusSeconds(1), newLock,
                    newExpire, 100L, takeoverAt.plusSeconds(1)));
        }

        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord record = mapper(session).findByKey(KEY);
            assertNotNull(record);
            assertEquals("IN_PROGRESS", record.status());
            assertNull(record.responseCode());
            assertNull(record.responseSummary());
            assertEquals(newLock, record.lockedUntil());
            assertEquals(newExpire, record.expiresAt());
            assertEquals(BIZ_TYPE, record.bizType());
            assertEquals(1001L, record.bizId());
            assertEquals(HASH_A, record.requestHash());
        }
        assertEquals(99L, jdbc.queryForObject(
                "SELECT created_by FROM erp_idempotency_record WHERE idem_key = ?", Long.class, KEY));
        assertEquals("", jdbc.queryForObject(
                "SELECT token FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key = ? "
                        + "AND response_code IS NULL AND response_summary IS NULL "
                        + "AND http_status IS NULL AND response_json IS NULL",
                Integer.class, KEY));
    }

    @Test
    void takeoverRecordForInProgressRequiresExpiredLeaseBoundaryAndMatchingHash()
    {
        try (SqlSession session = factory.openSession(true))
        {
            assertEquals(1, mapper(session).insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, LOCKED, EXPIRES, 42L, T0));
        }

        Instant newLock = T0.plusSeconds(500);
        Instant newExpire = T0.plusSeconds(9L * 86400L);
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecordMapper mapper = mapper(session);
            assertEquals(0, mapper.takeoverRecord(KEY, HASH_A, "IN_PROGRESS", T0.plusSeconds(119), newLock,
                    newExpire, 99L, T0.plusSeconds(119)), "租约未到期不得接管");
            assertEquals(0, mapper.takeoverRecord(KEY, "wrong-hash", "IN_PROGRESS", LOCKED, newLock, newExpire,
                    99L, LOCKED), "请求摘要不一致不得接管");
            assertEquals(1, mapper.takeoverRecord(KEY, HASH_A, "IN_PROGRESS", LOCKED, newLock, newExpire, 99L,
                    LOCKED), "locked_until 等于当前时间按过期处理");
            assertEquals(0, mapper.takeoverRecord(KEY, HASH_A, "IN_PROGRESS", LOCKED, newLock.plusSeconds(100),
                    newExpire, 100L, LOCKED.plusSeconds(1)), "新租约生效后旧租约条件不得再次接管");
        }

        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord record = mapper(session).findByKey(KEY);
            assertNotNull(record);
            assertEquals("IN_PROGRESS", record.status());
            assertEquals(newLock, record.lockedUntil());
            assertEquals(newExpire, record.expiresAt());
        }
        assertEquals(99L, jdbc.queryForObject(
                "SELECT created_by FROM erp_idempotency_record WHERE idem_key = ?", Long.class, KEY));
    }

    @Test
    void markCompletedOnlyTransitionsInProgressAndCannotBeOverwritten()
    {
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecordMapper mapper = mapper(session);
            assertEquals(1, mapper.insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, LOCKED, EXPIRES, 42L, T0));
            assertEquals(1, mapper.markCompleted(KEY, "SUCCESS", "reversalDocNo=RV-1", T0.plusSeconds(30)));
            assertEquals(0, mapper.markCompleted(KEY, "SUCCESS", "second", T0.plusSeconds(31)));
            assertEquals(0, mapper.markFailed(KEY, "BIZ_ERROR", "late failure", T0.plusSeconds(31)));
            assertEquals(0, mapper.takeoverRecord(KEY, HASH_A, "FAILED", T0.plusSeconds(31), LOCKED, EXPIRES, 99L,
                    T0.plusSeconds(31)));
            assertEquals(0, mapper.takeoverRecord(KEY, HASH_A, "COMPLETED", T0.plusSeconds(31), LOCKED, EXPIRES, 99L,
                    T0.plusSeconds(31)));
        }

        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord record = mapper(session).findByKey(KEY);
            assertNotNull(record);
            assertEquals("COMPLETED", record.status());
            assertEquals("SUCCESS", record.responseCode());
            assertEquals("reversalDocNo=RV-1", record.responseSummary());
            assertEquals(T0.plusSeconds(30), record.lockedUntil());
        }
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key = ? "
                        + "AND updated_time = locked_until",
                Integer.class, KEY));
    }

    @Test
    void markCompletedAcceptsNullSummary()
    {
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecordMapper mapper = mapper(session);
            assertEquals(1, mapper.insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, LOCKED, EXPIRES, 42L, T0));
            assertEquals(1, mapper.markCompleted(KEY, "SUCCESS", null, T0.plusSeconds(30)));
        }
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord record = mapper(session).findByKey(KEY);
            assertNotNull(record);
            assertEquals("COMPLETED", record.status());
            assertNull(record.responseSummary());
        }
    }

    @Test
    void markFailedOnlyTransitionsInProgressAndAllowsFailedTakeover()
    {
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecordMapper mapper = mapper(session);
            assertEquals(1, mapper.insertInProgress(KEY, BIZ_TYPE, 1001L, HASH_A, LOCKED, EXPIRES, 42L, T0));
            assertEquals(1, mapper.markFailed(KEY, "BIZ_ERROR", "boom", T0.plusSeconds(30)));
            assertEquals(0, mapper.markFailed(KEY, "BIZ_ERROR", "second", T0.plusSeconds(31)));
            assertEquals(0, mapper.markCompleted(KEY, "SUCCESS", "late complete", T0.plusSeconds(31)));
        }

        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecord failed = mapper(session).findByKey(KEY);
            assertNotNull(failed);
            assertEquals("FAILED", failed.status());
            assertEquals("BIZ_ERROR", failed.responseCode());
            assertEquals("boom", failed.responseSummary());
            assertEquals(T0.plusSeconds(30), failed.lockedUntil());
        }
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM erp_idempotency_record WHERE idem_key = ? "
                        + "AND updated_time = locked_until",
                Integer.class, KEY));

        Instant takeoverAt = T0.plusSeconds(40);
        Instant newLock = T0.plusSeconds(300);
        Instant newExpire = T0.plusSeconds(8L * 86400L);
        try (SqlSession session = factory.openSession(true))
        {
            IdempotencyRecordMapper mapper = mapper(session);
            assertEquals(1, mapper.takeoverRecord(KEY, HASH_A, "FAILED", takeoverAt, newLock, newExpire, 7L,
                    takeoverAt));
            IdempotencyRecord tookOver = mapper.findByKey(KEY);
            assertNotNull(tookOver);
            assertEquals("IN_PROGRESS", tookOver.status());
            assertNull(tookOver.responseCode());
            assertNull(tookOver.responseSummary());
            assertEquals(newLock, tookOver.lockedUntil());
            assertEquals(newExpire, tookOver.expiresAt());
            assertTrue(tookOver.lockedUntil().isAfter(takeoverAt));
        }
    }

    private static IdempotencyRecordMapper mapper(SqlSession session)
    {
        return session.getMapper(IdempotencyRecordMapper.class);
    }
}
