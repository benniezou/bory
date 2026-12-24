package com.bory.quartz.util;

import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import com.bory.quartz.domain.ScheduleJob;

/**
 * 定时任务处理（禁止并发执行）
 * 
 * @author bory
 *
 */
@DisallowConcurrentExecution
public class DisallowConcurrentJobExecution extends AbstractJob
{
    @Override
    protected void doExecute(JobExecutionContext context, ScheduleJob sysJob) throws Exception
    {
        JobInvokeUtil.invokeMethod(sysJob);
    }
}
