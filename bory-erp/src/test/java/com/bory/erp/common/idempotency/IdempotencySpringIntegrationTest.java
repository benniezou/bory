package com.bory.erp.common.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import javax.sql.DataSource;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Spring + MyBatis-Spring + H2 端到端验证：Mapper 扫描注册、唯一键异常翻译、
 * 独立事务落库与已完成回放。
 */
class IdempotencySpringIntegrationTest
{
    private static final String RESOURCE = "mapper/common/IdempotencyRecordMapper.xml";

    private static final String KEY = "REVERSE:RECEIPT:1001:v3";

    private static final String BIZ_TYPE = "RECEIPT_REVERSE";

    private static final String HASH_A = "hash-a";

    private DataSource dataSource;

    private JdbcTemplate jdbc;

    private AnnotationConfigApplicationContext context;

    private IdempotencyExecutor executor;

    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() throws Exception
    {
        String url = "jdbc:h2:mem:erp_idem_spring_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        dataSource = new DriverManagerDataSource(url, "sa", "");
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

        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setMapperLocations(new Resource[] { new ClassPathResource(RESOURCE) });
        factoryBean.afterPropertiesSet();
        SqlSessionFactory sqlSessionFactory = factoryBean.getObject();

        transactionManager = new DataSourceTransactionManager(dataSource);
        context = new AnnotationConfigApplicationContext();
        context.register(ProxyConfig.class, IdempotencyMapperConfig.class, IdempotencyTxOperations.class,
                IdempotencyExecutor.class);
        context.registerBean("dataSource", DataSource.class, () -> dataSource);
        context.registerBean("sqlSessionFactory", SqlSessionFactory.class, () -> sqlSessionFactory);
        context.registerBean("transactionManager", PlatformTransactionManager.class, () -> transactionManager);
        context.refresh();
        executor = context.getBean(IdempotencyExecutor.class);
    }

    @AfterEach
    void tearDown()
    {
        if (context != null)
        {
            context.close();
        }
    }

    @Test
    void mapperScanRegistersSingleMapperAndCompletedResultIsReplayedFromDatabase()
    {
        assertEquals(1, context.getBeanNamesForType(IdempotencyRecordMapper.class).length);

        IdempotencyExecutionResult<String> first = executor.execute(command(HASH_A), () -> "RV-1",
                value -> "reversalDocNo=" + value);

        assertFalse(first.replayed());
        assertEquals("COMPLETED", first.status());
        assertEquals("SUCCESS", first.responseCode());
        assertEquals("reversalDocNo=RV-1", first.responseSummary());
        assertEquals("RV-1", first.data());
        assertEquals("COMPLETED", jdbc.queryForObject(
                "SELECT status FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals("SUCCESS", jdbc.queryForObject(
                "SELECT response_code FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals("reversalDocNo=RV-1", jdbc.queryForObject(
                "SELECT response_summary FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));

        IdempotencyExecutionResult<String> replay = executor.execute(command(HASH_A), () -> {
            throw new AssertionError("已完成记录不得再次执行业务动作");
        }, value -> "should-not-run");

        assertTrue(replay.replayed());
        assertEquals("COMPLETED", replay.status());
        assertEquals("SUCCESS", replay.responseCode());
        assertEquals("reversalDocNo=RV-1", replay.responseSummary());
        assertNull(replay.data());

        IdempotencyConflictException mismatch = assertThrows(IdempotencyConflictException.class,
                () -> executor.execute(command("hash-other"), () -> "RV-2", value -> "reversalDocNo=RV-2"));
        assertEquals("IDEM_HASH_MISMATCH", mismatch.getCode());
        assertEquals("reversalDocNo=RV-1", jdbc.queryForObject(
                "SELECT response_summary FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
    }

    @Test
    void businessFailurePersistsFailedRecordDespiteOuterRollbackThenSameRequestCanRetry()
    {
        TransactionTemplate outer = new TransactionTemplate(transactionManager);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> outer.execute(status -> executor.execute(command(HASH_A), () -> {
                    throw new IllegalStateException("库存不足");
                }, value -> "unused")));

        assertEquals("库存不足", thrown.getMessage());
        assertEquals("FAILED", jdbc.queryForObject(
                "SELECT status FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals("BIZ_ERROR", jdbc.queryForObject(
                "SELECT response_code FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals("库存不足", jdbc.queryForObject(
                "SELECT response_summary FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));

        IdempotencyExecutionResult<String> retry = executor.execute(command(HASH_A), () -> "RV-2",
                value -> "reversalDocNo=" + value);

        assertFalse(retry.replayed());
        assertEquals("COMPLETED", retry.status());
        assertEquals("RV-2", retry.data());
        assertEquals("COMPLETED", jdbc.queryForObject(
                "SELECT status FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals("reversalDocNo=RV-2", jdbc.queryForObject(
                "SELECT response_summary FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
    }

    @Test
    void expiredInProgressLeaseIsTakenOverAndCompleted()
    {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        jdbc.update("""
                INSERT INTO erp_idempotency_record
                (idem_key, biz_type, biz_id, request_hash, status, token, locked_until, expires_at,
                 created_by, created_time, updated_time)
                VALUES (?, ?, 1001, ?, 'IN_PROGRESS', '', ?, ?, 42, ?, ?)
                """, KEY, BIZ_TYPE, HASH_A, java.sql.Timestamp.from(now.minusSeconds(10)),
                java.sql.Timestamp.from(now.plusSeconds(7L * 86400L)), java.sql.Timestamp.from(now),
                java.sql.Timestamp.from(now));

        IdempotencyExecutionResult<String> result = executor.execute(command(HASH_A), () -> "RV-3",
                value -> "reversalDocNo=" + value);

        assertFalse(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("RV-3", result.data());
        assertEquals("COMPLETED", jdbc.queryForObject(
                "SELECT status FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
        assertEquals("reversalDocNo=RV-3", jdbc.queryForObject(
                "SELECT response_summary FROM erp_idempotency_record WHERE idem_key = ?", String.class, KEY));
    }

    private static IdempotencyCommand command(String requestHash)
    {
        return new IdempotencyCommand(KEY, BIZ_TYPE, 1001L, requestHash, 42L, 120L, 7L * 86400L);
    }

    @Configuration
    @EnableTransactionManagement
    static class ProxyConfig
    {
    }
}
