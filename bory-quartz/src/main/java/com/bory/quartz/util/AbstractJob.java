package com.bory.quartz.util;

import java.time.Duration;
import java.util.Date;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.bory.common.constant.Constants;
import com.bory.common.constant.ScheduleConstants;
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

    @Override
    public void execute(JobExecutionContext context)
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
            // 同一触发时刻的令牌保留 1 小时且不主动释放：多实例同时触发时只有一个节点能执行本次
            String fireKey = "bory:quartz:fired:" + sysJob.getJobId() + ":" + fireTime.getTime();
            if (DistributedLockUtils.tryLock(fireKey, Duration.ofHours(1)) == null)
            {
                log.info("任务[{}]本次触发已由其他实例执行，跳过: jobId={}, fireTime={}",
                        sysJob.getJobName(), sysJob.getJobId(), fireTime);
                return;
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
        sysJobLog.setJobMessage(sysJobLog.getJobName() + " 总共耗时：" + runMs + "毫秒");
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
