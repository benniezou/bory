package com.bory.quartz.util;

import org.quartz.JobExecutionContext;
import com.bory.quartz.domain.ScheduleJob;

/**
 * 定时任务处理（允许并发执行）
 * 
 * @author bory
 *
 */
public class JobExecution extends AbstractJob
{
    @Override
    protected void doExecute(JobExecutionContext context, ScheduleJob sysJob) throws Exception
    {
        JobInvokeUtil.invokeMethod(sysJob);
    }
}
