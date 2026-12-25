package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.mapper.ApiOutboundAttemptMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundOutboxMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundTaskMapper;
import com.bory.dataproc.outbound.service.RetentionCleaner;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * R8-OUTBOUND-4：每批清理的选行、归档与三张表删除必须落在同一个事务边界内，
 * 任一语句失败整批回滚，不允许出现「已归档未删除」或「已删除未归档」的半成品。
 */
class RetentionCleanerTransactionTest
{
    @Test
    void archiveAndDeletesShareOneBatchTransaction()
    {
        Fixture fixture = new Fixture();

        RetentionCleaner.CleanResult result = fixture.cleaner.cleanNow(0);

        assertEquals(2L, result.archived());
        assertEquals(2L, result.deleted());
        assertEquals(1, result.batches());
        assertEquals(List.of("begin", "select", "archive", "archiveAttempts", "deleteAttempts", "deleteOutbox",
                        "deleteTasks", "commit"),
                fixture.tx.events);
    }

    @Test
    void failureInDeleteRollsBackWholeBatchIncludingArchive()
    {
        Fixture fixture = new Fixture();
        doAnswer(inv -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "删主表必须在批次事务内");
            fixture.tx.events.add("deleteTasks");
            throw new IllegalStateException("delete failed");
        }).when(fixture.taskMapper).delete(any());

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> fixture.cleaner.cleanNow(0));

        assertEquals("delete failed", ex.getMessage());
        assertEquals(List.of("begin", "select", "archive", "archiveAttempts", "deleteAttempts", "deleteOutbox",
                "deleteTasks", "rollback"), fixture.tx.events);
    }

    @Test
    void stateChangedBetweenSelectAndDeleteRollsBackWholeBatch()
    {
        Fixture fixture = new Fixture();
        doAnswer(inv -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "删主表必须在批次事务内");
            fixture.tx.events.add("deleteTasks");
            return 1;
        }).when(fixture.taskMapper).delete(any());

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> fixture.cleaner.cleanNow(0));

        assertTrue(ex.getMessage().contains("selected=2") && ex.getMessage().contains("deleted=1"),
                "必须明确暴露选中/删除行数不一致: " + ex.getMessage());
        assertEquals(List.of("begin", "select", "archive", "archiveAttempts", "deleteAttempts", "deleteOutbox",
                "deleteTasks", "rollback"), fixture.tx.events);
    }

    private static final class Fixture
    {
        private final ApiOutboundTaskMapper taskMapper = mock(ApiOutboundTaskMapper.class);
        private final ApiOutboundAttemptMapper attemptMapper = mock(ApiOutboundAttemptMapper.class);
        private final ApiOutboundOutboxMapper outboxMapper = mock(ApiOutboundOutboxMapper.class);
        private final RecordingTransactionManager tx = new RecordingTransactionManager();
        private final RetentionCleaner cleaner;

        private Fixture()
        {
            OutboundProperties props = new OutboundProperties();
            props.getRetention().setRetainDays(0);
            props.getRetention().setBatchSize(10);
            props.getRetention().setMaxBatches(1);
            props.getRetention().setArchiveEnabled(true);
            props.getRetention().setBatchSleepMillis(0L);
            when(taskMapper.selectDbNow()).thenReturn(new Date());
            when(taskMapper.selectArchivableTaskIds(any(), anyInt())).thenAnswer(inv -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "选行必须在批次事务内");
                tx.events.add("select");
                return List.of(101L, 102L);
            });
            when(attemptMapper.archiveTasks(anyList())).thenAnswer(inv -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "归档必须在批次事务内");
                tx.events.add("archive");
                return 2;
            });
            when(attemptMapper.archiveAttempts(anyList())).thenAnswer(inv -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive(),
                        "尝试归档必须在批次事务内");
                tx.events.add("archiveAttempts");
                return 2;
            });
            when(attemptMapper.delete(any())).thenAnswer(inv -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "删尝试表必须在批次事务内");
                tx.events.add("deleteAttempts");
                return 2;
            });
            when(outboxMapper.delete(any())).thenAnswer(inv -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "删 Outbox 必须在批次事务内");
                tx.events.add("deleteOutbox");
                return 2;
            });
            when(taskMapper.delete(any())).thenAnswer(inv -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "删任务表必须在批次事务内");
                tx.events.add("deleteTasks");
                return 2;
            });
            cleaner = new RetentionCleaner(taskMapper, attemptMapper, outboxMapper, props);
            cleaner.setTransactionManager(tx);
        }
    }

    private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager
    {
        private final List<String> events = new ArrayList<>();

        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
            events.add("begin");
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
            events.add("commit");
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
            events.add("rollback");
        }
    }
}
