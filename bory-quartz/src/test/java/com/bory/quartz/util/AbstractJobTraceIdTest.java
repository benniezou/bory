package com.bory.quartz.util;

import java.time.Duration;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.slf4j.MDC;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.bory.common.constant.ScheduleConstants;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.domain.ScheduleJobLog;
import com.bory.quartz.service.IScheduleJobLogService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * N-181 剩余项：Quartz 触发线程不在 {@code TraceIdFilter} 覆盖范围内，MDC 全程为空，
 * 因此任务体内产生的日志与落库（含五张带 trace_id 的审计表）串不上任何一次请求。
 * <p>
 * 口径：每次触发在 {@link AbstractJob#execute} 入口处放一个「本次触发」的 traceId
 * （{@code job-<jobId>-<fireMillis>}，与去重火 key 同一时刻来源，可在 sys_job_log 时间轴上对齐），
 * 结束必须在 finally 里清干净——Quartz 工作线程是复用的，留一个旧 id 等于把下一次触发
 * 错误地归到上一次；跳过执行（去重命中）与异常路径同样要清。
 */
class AbstractJobTraceIdTest
{
    private static final Long JOB_ID = 42L;
    /** 固定触发时刻，保证期望串可逐字断言 */
    private static final long FIRE_MILLIS = 1766515200000L;
    private static final String EXPECTED_TRACE_ID = "job-" + JOB_ID + "-" + FIRE_MILLIS;

    /** 记录任务体内看到的 traceId */
    private static class RecordingJob extends AbstractJob
    {
        private String traceIdDuringRun;
        private boolean ran;

        @Override
        protected void doExecute(JobExecutionContext context, ScheduleJob sysJob)
        {
            ran = true;
            traceIdDuringRun = MDC.get(TraceIdFilter.TRACE_ID_KEY);
        }
    }

    /** 业务方法抛异常的任务，用于验证失败路径同样在 traceId 作用域内 */
    private static class FailingJob extends AbstractJob
    {
        @Override
        protected void doExecute(JobExecutionContext context, ScheduleJob sysJob)
        {
            throw new IllegalStateException("业务方法失败");
        }
    }

    private static JobExecutionContext firingContext()
    {
        ScheduleJob job = new ScheduleJob();
        job.setJobId(JOB_ID);
        job.setJobName("示例任务");
        job.setJobGroup("DEFAULT");
        job.setInvokeTarget("sampleTaskBean.run()");
        JobDataMap dataMap = new JobDataMap();
        dataMap.put(ScheduleConstants.TASK_PROPERTIES, job);

        JobExecutionContext context = mock(JobExecutionContext.class);
        when(context.getMergedJobDataMap()).thenReturn(dataMap);
        when(context.getScheduledFireTime()).thenReturn(new Date(FIRE_MILLIS));
        return context;
    }

    /** 把 addJobLog 的落库桩塞进静态 SpringUtils，顺带记录写库时刻的 traceId */
    private static AtomicReference<String> stubJobLogService(MockedStatic<SpringUtils> spring)
    {
        AtomicReference<String> traceAtLogWrite = new AtomicReference<>();
        IScheduleJobLogService logService = mock(IScheduleJobLogService.class);
        doAnswer(invocation ->
        {
            traceAtLogWrite.set(MDC.get(TraceIdFilter.TRACE_ID_KEY));
            return 1;
        }).when(logService).addJobLog(any(ScheduleJobLog.class));
        spring.when(() -> SpringUtils.getBean(IScheduleJobLogService.class)).thenReturn(logService);
        return traceAtLogWrite;
    }

    @Test
    void jobBodySeesFireScopedTraceId()
    {
        RecordingJob job = new RecordingJob();
        try (MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            stubJobLogService(spring);
            job.execute(firingContext());
        }
        assertTrue(job.ran);
        assertEquals(EXPECTED_TRACE_ID, job.traceIdDuringRun);
    }

    /** Quartz 线程复用：本次触发结束必须把 MDC 交还干净，否则下一次触发顶着上一次的 id。 */
    @Test
    void traceIdIsClearedWhenJobFinishes()
    {
        RecordingJob job = new RecordingJob();
        try (MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            stubJobLogService(spring);
            job.execute(firingContext());
        }
        assertNull(MDC.get(TraceIdFilter.TRACE_ID_KEY));
    }

    /** 去重命中直接 return 的分支也要清理——它同样跑在复用线程上。 */
    @Test
    void dedupSkipRunsNoJobBodyAndLeavesNoTraceId()
    {
        RecordingJob job = new RecordingJob();
        try (MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            stubJobLogService(spring);
            @SuppressWarnings("unchecked")
            ValueOperations<String, String> valueOps = mock(ValueOperations.class);
            when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(Boolean.FALSE);
            StringRedisTemplate redis = mock(StringRedisTemplate.class);
            when(redis.opsForValue()).thenReturn(valueOps);
            spring.when(() -> SpringUtils.getBean(StringRedisTemplate.class)).thenReturn(redis);

            job.execute(firingContext());
        }
        assertFalse(job.ran, "另一实例已执行本次触发，任务体不该再跑");
        assertNull(MDC.get(TraceIdFilter.TRACE_ID_KEY));
    }

    /** 失败路径：sys_job_log 落库时仍在同一次触发的 traceId 作用域内 */
    @Test
    void failingJobWritesJobLogInsideTraceIdScope()
    {
        AtomicReference<String> traceAtLogWrite;
        try (MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            traceAtLogWrite = stubJobLogService(spring);
            new FailingJob().execute(firingContext());
        }
        assertEquals(EXPECTED_TRACE_ID, traceAtLogWrite.get());
        assertNull(MDC.get(TraceIdFilter.TRACE_ID_KEY));
    }
}
