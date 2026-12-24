package com.bory.quartz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.Date;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.constant.ScheduleConstants;
import com.bory.common.utils.DistributedLockUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.domain.ScheduleJobLog;
import com.bory.quartz.service.IScheduleJobLogService;
import com.bory.quartz.util.AbstractJob;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

/**
 * N-177：Redis 故障时 fireKey 去重静默失效。
 *
 * 本轮只修"不可见"：哨兵令牌必须与"真抢到"区分开，既落 WARN 也落 sys_job_log.job_message。
 * 是否改成 fail-closed（跳过执行）属可用性裁决，本用例断言当前"仍执行"的产品取舍，改裁决时同步改断言。
 */
class AbstractJobFireDedupTest
{
    private static final long FIRE_TIME = 1700000000000L;
    private static final String DEGRADED_MARKER = "未去重";

    private RecordingJob job;
    private IScheduleJobLogService jobLogService;
    private Logger dedupLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() throws Exception
    {
        jobLogService = mock(IScheduleJobLogService.class);
        ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
        when(beanFactory.getBean(IScheduleJobLogService.class)).thenReturn(jobLogService);
        setBeanFactory(beanFactory);

        job = new RecordingJob();
        dedupLogger = (Logger) LoggerFactory.getLogger(AbstractJob.class);
        appender = new ListAppender<>();
        appender.start();
        dedupLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        dedupLogger.detachAppender(appender);
        appender.stop();
        setBeanFactory(null);
    }

    @Test
    void skipsWhenAnotherInstanceHoldsTheFireToken()
    {
        try (MockedStatic<DistributedLockUtils> locks = mockStatic(DistributedLockUtils.class))
        {
            locks.when(() -> DistributedLockUtils.tryLock(anyString(), any(Duration.class))).thenReturn(null);

            job.execute(fireContext());
        }

        assertEquals(0, job.runs, "锁被其他实例持有时不应执行任务");
        verify(jobLogService, org.mockito.Mockito.never()).addJobLog(any());
    }

    @Test
    void degradedTokenStillRunsButIsVisibleInLogAndJobMessage()
    {
        try (MockedStatic<DistributedLockUtils> locks = mockStatic(DistributedLockUtils.class))
        {
            locks.when(() -> DistributedLockUtils.tryLock(anyString(), any(Duration.class)))
                    .thenReturn(DistributedLockUtils.UNAVAILABLE_TOKEN);

            job.execute(fireContext());
        }

        assertEquals(1, job.runs, "Redis 故障期间任务仍需执行（既有产品取舍）");
        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.WARN
                        && event.getFormattedMessage().contains(DEGRADED_MARKER)),
                "去重静默失效无 WARN 信号: " + appender.list);
        assertTrue(capturedJobMessage().contains(DEGRADED_MARKER),
                "sys_job_log.job_message 未记录本次触发未去重: " + capturedJobMessage());
    }

    @Test
    void normalTokenIsNotMarkedDegraded()
    {
        try (MockedStatic<DistributedLockUtils> locks = mockStatic(DistributedLockUtils.class))
        {
            locks.when(() -> DistributedLockUtils.tryLock(anyString(), any(Duration.class)))
                    .thenReturn("8f0c1c2e-0000-0000-0000-000000000001");

            job.execute(fireContext());
        }

        assertEquals(1, job.runs);
        assertFalse(capturedJobMessage().contains(DEGRADED_MARKER),
                "正常抢锁被误标为未去重: " + capturedJobMessage());
        assertTrue(appender.list.stream().noneMatch(event -> event.getLevel() == Level.WARN),
                "正常抢锁不应产生 WARN: " + appender.list);
    }

    private String capturedJobMessage()
    {
        ArgumentCaptor<ScheduleJobLog> captor = ArgumentCaptor.forClass(ScheduleJobLog.class);
        verify(jobLogService).addJobLog(captor.capture());
        return captor.getValue().getJobMessage();
    }

    private static JobExecutionContext fireContext()
    {
        ScheduleJob sysJob = new ScheduleJob();
        sysJob.setJobId(7L);
        sysJob.setJobName("库存日结");
        sysJob.setJobGroup("DEFAULT");
        sysJob.setInvokeTarget("springTaskUtils.inventoryDaily()");

        JobDataMap dataMap = new JobDataMap();
        dataMap.put(ScheduleConstants.TASK_PROPERTIES, sysJob);

        JobExecutionContext context = mock(JobExecutionContext.class);
        when(context.getMergedJobDataMap()).thenReturn(dataMap);
        when(context.getScheduledFireTime()).thenReturn(new Date(FIRE_TIME));
        when(context.getFireTime()).thenReturn(new Date(FIRE_TIME));
        return context;
    }

    private static void setBeanFactory(ConfigurableListableBeanFactory beanFactory) throws Exception
    {
        Field field = SpringUtils.class.getDeclaredField("beanFactory");
        field.setAccessible(true);
        field.set(null, beanFactory);
    }

    static class RecordingJob extends AbstractJob
    {
        private int runs;

        @Override
        protected void doExecute(JobExecutionContext context, ScheduleJob sysJob)
        {
            runs++;
        }
    }
}
