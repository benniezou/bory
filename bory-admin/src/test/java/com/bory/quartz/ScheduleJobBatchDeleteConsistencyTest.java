package com.bory.quartz;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.bory.common.exception.ServiceException;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.mapper.ScheduleJobMapper;
import com.bory.quartz.service.impl.ScheduleJobServiceImpl;
import com.bory.quartz.util.ScheduleUtils;

/**
 * BORY-12-0343：批量删除任务遇不存在 ID 抛 NPE 回滚 DB，但调度器条目已真实删除（库与调度器分裂）。
 *
 * <p>期望语义：① deleteJobByIds 先整批校验 ID（null / 库中不存在）再执行，任一无效即整批拒绝并给出
 * 明确提示（ServiceException，走全局异常处理器返回给前端）；② 调度器摘除动作推迟到事务提交成功之后，
 * 回滚时调度器保持原样；③ deleteJob(null) / deleteJobByIds(null) 是安全空操作，不再 NPE。</p>
 *
 * <p>说明：bory-quartz 模块无测试基建（pom 无 junit/mockito 依赖），按仓内既有约定
 * （见 {@code ScheduleJobSchedulerStatusTest} 注释）测试放在依赖 bory-quartz 的 bory-admin 下。
 * 纯 Mockito，不启 Spring 上下文，事务同步用 {@link TransactionSynchronizationManager} 手工模拟。</p>
 */
class ScheduleJobBatchDeleteConsistencyTest
{
    private Scheduler scheduler;

    private ScheduleJobMapper jobMapper;

    private ScheduleJobServiceImpl service;

    @BeforeEach
    void setUp()
    {
        scheduler = mock(Scheduler.class);
        jobMapper = mock(ScheduleJobMapper.class);
        service = new ScheduleJobServiceImpl();
        ReflectionTestUtils.setField(service, "scheduler", scheduler);
        ReflectionTestUtils.setField(service, "jobMapper", jobMapper);
    }

    @AfterEach
    void tearDown()
    {
        if (TransactionSynchronizationManager.isSynchronizationActive())
        {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private static ScheduleJob job(Long jobId, String group)
    {
        ScheduleJob job = new ScheduleJob();
        job.setJobId(jobId);
        job.setJobName("job-" + jobId);
        job.setJobGroup(group);
        job.setInvokeTarget("ryTask.ryNoParams");
        job.setCronExpression("0 0 0 1 1 ?");
        job.setStatus("0");
        job.setConcurrent("1");
        return job;
    }

    /** 手工触发已注册同步点的 afterCommit，模拟事务提交成功 */
    private static void fireAfterCommit()
    {
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations())
        {
            sync.afterCommit();
        }
    }

    // ---------- 用例 1：部分 ID 非法 → 明确提示，且整批零副作用 ----------

    @Test
    void batchDeleteWithUnknownIdRejectsWithClearMessageAndNoSideEffects() throws Exception
    {
        when(jobMapper.selectJobById(1L)).thenReturn(job(1L, "DEFAULT"));
        when(jobMapper.selectJobById(99L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.deleteJobByIds(new Long[] { 1L, 99L }));

        assertTrue(e.getMessage() != null && e.getMessage().contains("99"),
                "提示应指明非法 ID，实际：" + e.getMessage());
        verify(jobMapper, never()).deleteJobById(any());
        verify(scheduler, never()).deleteJob(any(JobKey.class));
    }

    // ---------- 用例 2：数组里混入 null ID → 同样整批拒绝 ----------

    @Test
    void batchDeleteWithNullElementIsRejectedWithoutSideEffects() throws Exception
    {
        when(jobMapper.selectJobById(1L)).thenReturn(job(1L, "DEFAULT"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.deleteJobByIds(new Long[] { 1L, null }));

        assertTrue(e.getMessage() != null, "非法 ID 需有明确提示");
        verify(jobMapper, never()).deleteJobById(any());
        verify(scheduler, never()).deleteJob(any(JobKey.class));
    }

    // ---------- 用例 3：deleteJobByIds(null / 空数组) 是安全空操作 ----------

    @Test
    void batchDeleteWithNullArrayIsNoOp() throws Exception
    {
        assertDoesNotThrow(() -> service.deleteJobByIds(null));
        assertDoesNotThrow(() -> service.deleteJobByIds(new Long[0]));
        verifyNoInteractions(jobMapper);
        verifyNoInteractions(scheduler);
    }

    // ---------- 用例 4：deleteJob(null) 不再 NPE，返回 0 且不碰任何资源 ----------

    @Test
    void deleteJobWithNullArgumentIsNoOpReturningZero() throws Exception
    {
        int rows = assertDoesNotThrow(() -> service.deleteJob(null));

        assertEquals(0, rows);
        verifyNoInteractions(jobMapper);
        verifyNoInteractions(scheduler);
    }

    // ---------- 用例 5：事务活跃时，调度器摘除推迟到提交之后 ----------

    @Test
    void schedulerRemovalIsDeferredUntilTransactionCommit() throws Exception
    {
        TransactionSynchronizationManager.initSynchronization();
        try
        {
            when(jobMapper.selectJobById(11L)).thenReturn(job(11L, "DEFAULT"));
            when(jobMapper.selectJobById(12L)).thenReturn(job(12L, "SYSTEM"));
            when(jobMapper.deleteJobById(any())).thenReturn(1);

            service.deleteJobByIds(new Long[] { 11L, 12L });

            // DB 删除在事务内已执行
            verify(jobMapper).deleteJobById(11L);
            verify(jobMapper).deleteJobById(12L);
            // 提交前调度器必须一条都没摘——否则回滚后库与调度器分裂
            verify(scheduler, never()).deleteJob(any(JobKey.class));

            fireAfterCommit();

            verify(scheduler).deleteJob(ScheduleUtils.getJobKey(11L, "DEFAULT"));
            verify(scheduler).deleteJob(ScheduleUtils.getJobKey(12L, "SYSTEM"));
        }
        finally
        {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    // ---------- 用例 6：事务回滚时，调度器条目必须原样保留 ----------

    @Test
    void schedulerUntouchedWhenTransactionRollsBack() throws Exception
    {
        TransactionSynchronizationManager.initSynchronization();
        try
        {
            when(jobMapper.selectJobById(13L)).thenReturn(job(13L, "DEFAULT"));
            when(jobMapper.deleteJobById(13L)).thenReturn(1);

            service.deleteJobByIds(new Long[] { 13L });

            // 模拟回滚：只触发 afterCompletion，不触发 afterCommit
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations())
            {
                sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }

            verify(scheduler, never()).deleteJob(any(JobKey.class));
        }
        finally
        {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
