package com.bory.quartz.util;

import java.time.Duration;
import java.util.Date;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import com.bory.common.constant.Constants;
import com.bory.common.constant.ScheduleConstants;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.DistributedLockUtils;
import com.bory.common.utils.ExceptionUtil;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.bean.BeanUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.domain.ScheduleJobLog;
import com.bory.quartz.service.IScheduleJobLogService;

/**
 * 抽象quartz调用
 *
 * @author bory
 */
public abstract class AbstractJob implements Job
{
    private static final Logger log = LoggerFactory.getLogger(AbstractJob.class);

    /**
     * 线程本地变量
     */
    private static final ThreadLocal<Date> threadLocal = new ThreadLocal<>();

    /** 本次触发的 fireKey 去重是否因 Redis 故障而失效，落 WARN 与 sys_job_log 以便事后分辨重复执行 */
    private boolean fireDedupDegraded;

    @Override
    public void execute(JobExecutionContext context)
    {
        try
        {
            executeWithTrace(context);
        }
        finally
        {
            MDC.remove(TraceIdFilter.TRACE_ID_KEY);
        }
    }

    /** 单次触发的实际执行：traceId 在去重判定前播种，回收统一交给 {@link #execute} 的 finally（含跳过分支）。 */
    private void executeWithTrace(JobExecutionContext context)
    {
        Object taskProperties = context.getMergedJobDataMap().get(ScheduleConstants.TASK_PROPERTIES);
        ScheduleJob sysJob;
        if (taskProperties instanceof ScheduleJob)
        {
            // 进程内调度直接复用注册时放入的对象，省掉每次执行的反射字段拷贝
            sysJob = (ScheduleJob) taskProperties;
        }
        else
        {
            sysJob = new ScheduleJob();
            if (taskProperties != null)
            {
                BeanUtils.copyBeanProp(sysJob, taskProperties);
            }
        }
        if (sysJob != null && sysJob.getJobId() != null)
        {
            Date fireTime = context.getScheduledFireTime() != null ? context.getScheduledFireTime() : context.getFireTime();
            MDC.put(TraceIdFilter.TRACE_ID_KEY, "job-" + sysJob.getJobId() + "-" + fireTime.getTime());
            // 同一触发时刻的令牌保留 1 小时且不主动释放：多实例同时触发时只有一个节点能执行本次
            String fireKey = "bory:quartz:fired:" + sysJob.getJobId() + ":" + fireTime.getTime();
            String fireToken = DistributedLockUtils.tryLock(fireKey, Duration.ofHours(1));
            if (fireToken == null)
            {
                log.info("任务[{}]本次触发已由其他实例执行，跳过: jobId={}, fireTime={}",
                        sysJob.getJobName(), sysJob.getJobId(), fireTime);
                return;
            }
            if (DistributedLockUtils.UNAVAILABLE_TOKEN.equals(fireToken))
            {
                fireDedupDegraded = true;
                log.warn("任务[{}]去重锁不可用（Redis 异常），本次触发未去重，多实例可能重复执行: jobId={}, fireTime={}",
                        sysJob.getJobName(), sysJob.getJobId(), fireTime);
            }
        }
        try
        {
            before(context, sysJob);
            if (sysJob != null)
            {
                doExecute(context, sysJob);
            }
            after(context, sysJob, null);
        }
        catch (Exception e)
        {
            log.error("任务执行异常  - ：", e);
            after(context, sysJob, e);
        }
    }

    /**
     * 执行前
     *
     * @param context 工作执行上下文对象
     * @param sysJob 系统计划任务
     */
    protected void before(JobExecutionContext context, ScheduleJob sysJob)
    {
        threadLocal.set(new Date());
    }

    /**
     * 执行后
     *
     * @param context 工作执行上下文对象
     * @param sysJob 系统计划任务
     */
    protected void after(JobExecutionContext context, ScheduleJob sysJob, Exception e)
    {
        Date startTime = threadLocal.get();
        threadLocal.remove();

        final ScheduleJobLog sysJobLog = new ScheduleJobLog();
        sysJobLog.setJobName(sysJob.getJobName());
        sysJobLog.setJobGroup(sysJob.getJobGroup());
        sysJobLog.setInvokeTarget(sysJob.getInvokeTarget());
        sysJobLog.setStartTime(startTime);
        sysJobLog.setEndTime(new Date());
        long runMs = sysJobLog.getEndTime().getTime() - sysJobLog.getStartTime().getTime();
        sysJobLog.setJobMessage(sysJobLog.getJobName() + " 总共耗时：" + runMs + "毫秒"
                + (fireDedupDegraded ? "（去重锁不可用，本次触发未去重）" : ""));
        if (e != null)
        {
            sysJobLog.setStatus(Constants.FAIL);
            String errorMsg = StringUtils.substring(ExceptionUtil.getExceptionMessage(e), 0, 2000);
            sysJobLog.setExceptionInfo(errorMsg);
        }
        else
        {
            sysJobLog.setStatus(Constants.SUCCESS);
        }

        // 写入数据库当中
        SpringUtils.getBean(IScheduleJobLogService.class).addJobLog(sysJobLog);
    }

    /**
     * 执行方法，由子类重载
     *
     * @param context 工作执行上下文对象
     * @param sysJob 系统计划任务
     * @throws Exception 执行过程中的异常
     */
    protected abstract void doExecute(JobExecutionContext context, ScheduleJob sysJob) throws Exception;
}
