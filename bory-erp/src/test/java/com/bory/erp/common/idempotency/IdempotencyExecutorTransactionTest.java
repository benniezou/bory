package com.bory.erp.common.idempotency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 验证幂等租约抢占/完成/失败释放通过独立 Bean 代理运行在 REQUIRES_NEW 事务中，
 * 业务异常导致外层事务回滚时 FAILED 记录仍独立提交。
 */
class IdempotencyExecutorTransactionTest
{
    private static final String KEY = "REVERSE:RECEIPT:1001:v3";

    private static final String BIZ_TYPE = "RECEIPT_REVERSE";

    private static final String HASH_A = "hash-a";

    private IdempotencyRecordMapper mapper;

    private RecordingTransactionManager transactionManager;

    private AnnotationConfigApplicationContext context;

    private IdempotencyExecutor executor;

    @BeforeEach
    void setUp()
    {
        mapper = mock(IdempotencyRecordMapper.class);
        transactionManager = new RecordingTransactionManager();

        context = new AnnotationConfigApplicationContext();
        context.register(ProxyConfig.class);
        context.registerBean("transactionManager", RecordingTransactionManager.class, () -> transactionManager);
        context.registerBean(IdempotencyRecordMapper.class, () -> mapper);
        context.register(IdempotencyTxOperations.class);
        context.register(IdempotencyExecutor.class);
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
    void successfulExecutionRunsAcquireAndCompleteInIndependentRequiresNewTransactions()
    {
        stubInsert(1);
        stubMarkCompleted("markCompleted");

        IdempotencyExecutionResult<String> result = executor.execute(command(), () -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(),
                    "业务动作应在独立幂等事务之外执行");
            transactionManager.events.add("business");
            return "ok";
        }, value -> "done");

        assertFalse(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("SUCCESS", result.responseCode());
        assertEquals("done", result.responseSummary());
        assertEquals("ok", result.data());
        assertEquals(List.of(
                "begin:REQUIRES_NEW", "insert", "commit",
                "business",
                "begin:REQUIRES_NEW", "markCompleted", "commit"), transactionManager.events);
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        verify(mapper, never()).markFailed(anyString(), anyString(), anyString(), any());
    }

    @Test
    void duplicateKeyInsideAcquireIsCaughtAndReplayReturnsAfterInnerCommit()
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                    transactionManager.events.add("insert");
                    throw new DuplicateKeyException("duplicate");
                });
        IdempotencyRecord completed = new IdempotencyRecord(KEY, BIZ_TYPE, 1001L, HASH_A, "COMPLETED",
                "SUCCESS", "reversalDocNo=RV-1", Instant.now().plusSeconds(60), Instant.now().plusSeconds(600));
        when(mapper.findByKey(KEY)).thenAnswer(invocation -> {
            transactionManager.events.add("find");
            return completed;
        });

        IdempotencyExecutionResult<String> result = executor.execute(command(), () -> "new", value -> "new");

        assertTrue(result.replayed());
        assertEquals("COMPLETED", result.status());
        assertEquals("reversalDocNo=RV-1", result.responseSummary());
        assertNull(result.data());
        assertEquals(List.of("begin:REQUIRES_NEW", "insert", "find", "commit", "find"),
                transactionManager.events);
        assertEquals(2, transactionManager.events.stream().filter("find"::equals).count());
    }

    @Test
    void businessFailureInsideOuterTransactionPersistsFailedDespiteOuterRollback()
    {
        stubInsert(1);
        when(mapper.markFailed(anyString(), anyString(), any(), any())).thenAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            transactionManager.events.add("markFailed");
            return 1;
        });

        TransactionTemplate outer = new TransactionTemplate(transactionManager);
        outer.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> outer.execute(status ->
                executor.execute(command(), () -> {
                    assertTrue(TransactionSynchronizationManager.isActualTransactionActive(),
                            "外层事务恢复后业务动作处于外层事务中");
                    transactionManager.events.add("business");
                    throw new IllegalStateException("库存不足");
                }, value -> "x")));

        assertEquals("库存不足", thrown.getMessage());
        assertEquals(List.of(
                "begin:REQUIRED",
                "suspend", "begin:REQUIRES_NEW", "insert", "commit", "resume",
                "business",
                "suspend", "begin:REQUIRES_NEW", "markFailed", "commit", "resume",
                "rollback"), transactionManager.events);
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        verify(mapper, never()).markCompleted(anyString(), anyString(), anyString(), any());
    }

    @Test
    void markFailedFailureRollsBackOnlyItsOwnTransactionAndOriginalExceptionStillPropagates()
    {
        stubInsert(1);
        when(mapper.markFailed(anyString(), anyString(), any(), any())).thenAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            transactionManager.events.add("markFailed");
            throw new IllegalStateException("db down");
        });
        IllegalStateException businessError = new IllegalStateException("biz boom");

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> executor.execute(command(), () -> {
                    transactionManager.events.add("business");
                    throw businessError;
                }, value -> "x"));

        assertEquals(businessError, thrown);
        assertEquals(List.of(
                "begin:REQUIRES_NEW", "insert", "commit",
                "business",
                "begin:REQUIRES_NEW", "markFailed", "rollback"), transactionManager.events);
    }

    @Test
    void transactionAnnotationsAndStandaloneSignaturesMatchContract() throws Exception
    {
        Method acquireLease = IdempotencyTxOperations.class.getMethod("acquireLease", IdempotencyCommand.class,
                Instant.class, Instant.class, Instant.class);
        Method markCompleted = IdempotencyTxOperations.class.getMethod("markCompleted", String.class, String.class,
                String.class, Instant.class);
        Method markFailed = IdempotencyTxOperations.class.getMethod("markFailed", String.class, String.class,
                String.class, Instant.class);
        for (Method method : List.of(acquireLease, markCompleted, markFailed))
        {
            Transactional annotation = method.getAnnotation(Transactional.class);
            assertNotNull(annotation, method.getName() + " 需要 @Transactional");
            assertEquals(Propagation.REQUIRES_NEW, annotation.propagation(), method.getName());
            assertTrue(Arrays.asList(annotation.rollbackFor()).contains(Exception.class), method.getName());
        }

        assertNotNull(IdempotencyExecutor.class.getConstructor(IdempotencyRecordMapper.class));
        assertNotNull(IdempotencyExecutor.class.getConstructor(IdempotencyRecordMapper.class, Clock.class));
        assertTrue(IdempotencyRecordMapper.class.isInterface());
        assertNotNull(IdempotencyRecordMapper.class.getAnnotation(Mapper.class));
    }

    private void stubInsert(int result)
    {
        when(mapper.insertInProgress(anyString(), anyString(), any(), anyString(), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    assertTrue(TransactionSynchronizationManager.isActualTransactionActive(),
                            "acquireLease 必须在事务中");
                    transactionManager.events.add("insert");
                    return result;
                });
    }

    private void stubMarkCompleted(String event)
    {
        when(mapper.markCompleted(anyString(), anyString(), anyString(), any())).thenAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(),
                    "markCompleted 必须在事务中");
            transactionManager.events.add(event);
            return 1;
        });
    }

    private static IdempotencyCommand command()
    {
        return new IdempotencyCommand(KEY, BIZ_TYPE, 1001L, HASH_A, 42L, 120L, 7L * 86400L);
    }

    private static String propagationName(int behavior)
    {
        if (behavior == TransactionDefinition.PROPAGATION_REQUIRES_NEW)
        {
            return "REQUIRES_NEW";
        }
        if (behavior == TransactionDefinition.PROPAGATION_REQUIRED)
        {
            return "REQUIRED";
        }
        return String.valueOf(behavior);
    }

    @Configuration
    @EnableTransactionManagement
    static class ProxyConfig
    {
    }

    private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager
    {
        private final List<String> events = new ArrayList<>();

        private boolean active;

        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected boolean isExistingTransaction(Object transaction)
        {
            return active;
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
            active = true;
            events.add("begin:" + propagationName(definition.getPropagationBehavior()));
        }

        @Override
        protected Object doSuspend(Object transaction)
        {
            boolean wasActive = active;
            active = false;
            events.add("suspend");
            return wasActive;
        }

        @Override
        protected void doResume(Object transaction, Object suspendedResources)
        {
            active = Boolean.TRUE.equals(suspendedResources);
            events.add("resume");
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
            events.add("commit");
            active = false;
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
            events.add("rollback");
            active = false;
        }
    }
}
