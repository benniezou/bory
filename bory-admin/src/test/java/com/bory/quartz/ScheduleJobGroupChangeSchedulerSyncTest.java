package com.bory.quartz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.quartz.JobDetail;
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
 * BORY-12-0344：编辑任务改 jobGroup 时，旧组名下的 JobDetail/Trigger 未摘除，形成双份调度。
 *
 * <p>采修复方向①（支持改组、以库中旧键为准摘除）：updateJob 先回查库里的旧 (jobName, jobGroup) 键，
 * 新键注册走 createScheduleJob 的 replace 语义留在事务内（失败即回滚、调度器不受影响）；
 * 键变化时对旧 JobKey 的 deleteJob 推迟到事务提交成功后执行，回滚则旧调度原样保留。</p>
 *
 * <p>纯 Mockito，不启 Spring 上下文；事务同步用 {@link TransactionSynchronizationManager} 手工模拟。</p>
 */
class ScheduleJobGroupChangeSchedulerSyncTest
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

    private static ScheduleJob job(Long jobId, String group, String status)
    {
        ScheduleJob job = new ScheduleJob();
        job.setJobId(jobId);
        job.setJobName("job-" + jobId);
        job.setJobGroup(group);
        job.setInvokeTarget("ryTask.ryNoParams");
        // 每年 1 月 1 日 0 点：保证 getNextExecution 非空，走 scheduleJob 注册分支
        job.setCronExpression("0 0 0 1 1 ?");
        job.setStatus(status);
        job.setConcurrent("1");
        return job;
    }

    private static void fireAfterCommit()
    {
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations())
        {
            sync.afterCommit();
        }
    }

    private JobDetail captureRegisteredDetail() throws Exception
    {
        ArgumentCaptor<JobDetail> captor = ArgumentCaptor.forClass(JobDetail.class);
        verify(scheduler).scheduleJob(captor.capture(), anySet(), anyBoolean());
        return captor.getValue();
    }

    // ---------- 用例 1：组名变更 → 新键注册，旧键在提交后被摘除 ----------

    @Test
    void changedGroupRegistersNewKeyAndRemovesOldKeyAfterCommit() throws Exception
    {
        TransactionSynchronizationManager.initSynchronization();
        try
        {
            when(jobMapper.selectJobById(201L)).thenReturn(job(201L, "DEFAULT", "0"));
            when(jobMapper.updateJob(any(ScheduleJob.class))).thenReturn(1);

            service.updateJob(job(201L, "SYSTEM", "0"));

            // 新键注册必须落在 SYSTEM 组下，且旧键 TASK_CLASS_NAME201@DEFAULT 还在
            JobDetail detail = captureRegisteredDetail();
            assertEquals("SYSTEM", detail.getKey().getGroup());

            // 提交前不摘旧键（注册若失败回滚，旧调度不能被误删）
            verify(scheduler, never()).deleteJob(any(JobKey.class));

            fireAfterCommit();

            // 关键断言：旧 (jobId, jobGroup) 键被摘除，不再形成双份调度
            verify(scheduler).deleteJob(ScheduleUtils.getJobKey(201L, "DEFAULT"));
        }
        finally
        {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    // ---------- 用例 2：回滚时旧键不被动 ----------

    @Test
    void oldKeyKeptIntactWhenTransactionRollsBack() throws Exception
    {
        TransactionSynchronizationManager.initSynchronization();
        try
        {
            when(jobMapper.selectJobById(202L)).thenReturn(job(202L, "DEFAULT", "0"));
            when(jobMapper.updateJob(any(ScheduleJob.class))).thenReturn(1);

            service.updateJob(job(202L, "SYSTEM", "0"));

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

    // ---------- 用例 3：组名未变 → 只有 replace 注册，不摘任何键 ----------

    @Test
    void sameGroupUpdateRegistersWithoutDeletingAnyKey() throws Exception
    {
        when(jobMapper.selectJobById(203L)).thenReturn(job(203L, "DEFAULT", "0"));
        when(jobMapper.updateJob(any(ScheduleJob.class))).thenReturn(1);

        service.updateJob(job(203L, "DEFAULT", "0"));

        JobDetail detail = captureRegisteredDetail();
        assertEquals("DEFAULT", detail.getKey().getGroup());
        fireAfterCommitIfActive();
        verify(scheduler, never()).deleteJob(any(JobKey.class));
    }

    // ---------- 用例 4：补丁不带组名 → 以库中组名为准，旧键不变 ----------

    @Test
    void patchWithoutGroupFallsBackToDbGroupAndKeepsKey() throws Exception
    {
        when(jobMapper.selectJobById(204L)).thenReturn(job(204L, "DEFAULT", "0"));
        when(jobMapper.updateJob(any(ScheduleJob.class))).thenReturn(1);

        ScheduleJob patch = job(204L, null, "0");
        service.updateJob(patch);

        JobDetail detail = captureRegisteredDetail();
        assertEquals("DEFAULT", detail.getKey().getGroup());
        assertEquals("DEFAULT", patch.getJobGroup());
        fireAfterCommitIfActive();
        verify(scheduler, never()).deleteJob(any(JobKey.class));
    }

    // ---------- 用例 5：任务不存在 → 明确拒绝，不写库也不动调度器 ----------

    @Test
    void unknownJobIdRejectedBeforeAnyWriteOrSchedulerTouch()
    {
        when(jobMapper.selectJobById(777L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.updateJob(job(777L, "SYSTEM", "0")));

        assertTrue(e.getMessage() != null && e.getMessage().contains("777"),
                "提示应指明任务 ID，实际：" + e.getMessage());
        verify(jobMapper, never()).updateJob(any(ScheduleJob.class));
        verifyNoInteractions(scheduler);
    }

    private static void fireAfterCommitIfActive()
    {
        if (TransactionSynchronizationManager.isSynchronizationActive())
        {
            fireAfterCommit();
        }
    }
}
