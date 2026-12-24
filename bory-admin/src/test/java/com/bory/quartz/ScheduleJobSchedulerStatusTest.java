package com.bory.quartz;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.quartz.JobDetail;
import org.quartz.Scheduler;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.constant.ScheduleConstants;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.mapper.ScheduleJobMapper;
import com.bory.quartz.service.impl.ScheduleJobServiceImpl;
import com.bory.quartz.util.ScheduleUtils;

/**
 * BORY-12-0187 / 0188：sys_job 状态与调度器必须同步——
 * 注册（含启动恢复、新增、编辑补丁）后，库里 status=1（暂停）的任务在调度器里也必须是暂停态，
 * 且编辑补丁不带状态时按库里权威状态注册，不带状态不抛 NPE。
 *
 * <p>注：原登记 BORY-12-0096「status=0 已暂停任务仍在执行」经复核为语义读反
 * （{@code ScheduleConstants.Status}：0 正常 / 1 暂停），已改判为误报；本测试覆盖其正确版本。</p>
 *
 * <p>说明：bory-quartz 模块无测试基建（无 src/test，pom 无 junit/mockito 依赖），
 * 故测试放在依赖 bory-quartz 的 bory-admin 下（主门禁亦跑 bory-admin）。</p>
 */
class ScheduleJobSchedulerStatusTest
{
    private Scheduler scheduler;

    @BeforeEach
    void setUp()
    {
        scheduler = mock(Scheduler.class);
    }

    private static ScheduleJob job(Long jobId, String status)
    {
        ScheduleJob job = new ScheduleJob();
        job.setJobId(jobId);
        job.setJobName("job-" + jobId);
        job.setJobGroup("DEFAULT");
        job.setInvokeTarget("boryTask.noParams");
        // 每年 1 月 1 日 0 点：保证 getNextExecution 非空，走 scheduleJob 注册分支
        job.setCronExpression("0 0 0 1 1 ?");
        job.setStatus(status);
        job.setConcurrent("1");
        return job;
    }

    @Test
    void createScheduleJobPausesTriggerWhenStatusIsPause() throws Exception
    {
        ScheduleUtils.createScheduleJob(scheduler, job(102L, ScheduleConstants.Status.PAUSE.getValue()));

        verify(scheduler).scheduleJob(any(JobDetail.class), anySet(), anyBoolean());
        verify(scheduler).pauseJob(ScheduleUtils.getJobKey(102L, "DEFAULT"));
    }

    @Test
    void createScheduleJobKeepsTriggerActiveWhenStatusIsNormal() throws Exception
    {
        ScheduleUtils.createScheduleJob(scheduler, job(103L, ScheduleConstants.Status.NORMAL.getValue()));

        verify(scheduler).scheduleJob(any(JobDetail.class), anySet(), anyBoolean());
        verify(scheduler, never()).pauseJob(any());
    }

    @Test
    void createScheduleJobToleratesNullStatusWithoutPausing() throws Exception
    {
        // status 为空不猜、不 NPE：按调用方保证当作正常态
        assertDoesNotThrow(() -> ScheduleUtils.createScheduleJob(scheduler, job(104L, null)));
        verify(scheduler, never()).pauseJob(any());
    }

    @Test
    void updateJobWithoutStatusInPatchReusesAuthoritativeDbStatus() throws Exception
    {
        ScheduleJobMapper jobMapper = mock(ScheduleJobMapper.class);
        // 库里 105 是暂停态（updateJob 的 SQL 对 status=null 不更新，DB 值保持不变）
        when(jobMapper.selectJobById(105L)).thenReturn(job(105L, ScheduleConstants.Status.PAUSE.getValue()));
        when(jobMapper.updateJob(any(ScheduleJob.class))).thenReturn(1);

        ScheduleJobServiceImpl service = new ScheduleJobServiceImpl();
        ReflectionTestUtils.setField(service, "scheduler", scheduler);
        ReflectionTestUtils.setField(service, "jobMapper", jobMapper);

        // 前端编辑补丁：不带 status
        ScheduleJob patch = job(105L, null);
        patch.setCronExpression("0 0 3 1 1 ?");
        service.updateJob(patch);

        verify(scheduler).scheduleJob(any(JobDetail.class), anySet(), anyBoolean());
        verify(scheduler).pauseJob(ScheduleUtils.getJobKey(105L, "DEFAULT"));
    }
}
