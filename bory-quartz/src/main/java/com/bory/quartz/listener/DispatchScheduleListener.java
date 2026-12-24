package com.bory.quartz.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.bory.common.constant.ScheduleConstants;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.event.DispatchScheduleEvent;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.service.IScheduleJobService;

/**
 * 数据调度变更监听器。
 *
 * <p>dataproc 保存/删除调度单后发布 {@link DispatchScheduleEvent}，在这里落到 sys_job 并同步
 * Quartz 调度器。调度注册的主动权放在 quartz 模块，dataproc 不再反向依赖 quartz，
 * 模块依赖保持 quartz → dataproc 单向。</p>
 *
 * <p>监听器内部吞掉全部异常：调度同步失败只影响"到点自动跑"，不该让调度单保存/删除失败。</p>
 *
 * @author bory
 */
@Component
public class DispatchScheduleListener
{
    private static final Logger log = LoggerFactory.getLogger(DispatchScheduleListener.class);

    /** 数据调度自动注册的 Quartz 任务组名 */
    public static final String DI_JOB_GROUP = "DI_DISPATCH";

    @Autowired
    private IScheduleJobService sysJobService;

    @EventListener
    public void onDispatchScheduleChanged(DispatchScheduleEvent event)
    {
        if (event == null || event.getDispatchId() == null)
        {
            return;
        }
        try
        {
            if (DispatchScheduleEvent.Action.DELETE == event.getAction())
            {
                removeJob(event.getDispatchId());
            }
            else
            {
                syncJob(event);
            }
        }
        catch (Exception e)
        {
            log.error("数据调度Quartz任务同步失败: dispatchId={}, err={}", event.getDispatchId(), e.getMessage());
        }
    }

    /**
     * 按调度单快照注册/更新/摘除任务：
     * 有有效 cron 才存在任务，状态 0 启用、其余一律按暂停处理。
     */
    private void syncJob(DispatchScheduleEvent event) throws Exception
    {
        Long dispatchId = event.getDispatchId();
        String jobName = jobNameOf(dispatchId);
        String invokeTarget = "dataMappingTask.executeMapping(" + dispatchId + "L)";
        String cron = event.getCronExpression();
        boolean hasCron = StringUtils.isNotEmpty(cron) && sysJobService.checkCronExpressionIsValid(cron);
        boolean enabled = "0".equals(event.getStatus());

        ScheduleJob exist = sysJobService.selectJobByGroupAndName(DI_JOB_GROUP, jobName);
        if (!hasCron)
        {
            // 调度单去掉了 cron：旧任务不能再留在调度器里空跑
            if (exist != null)
            {
                sysJobService.deleteJob(exist);
            }
            return;
        }

        String operator = event.getOperator();
        if (exist == null)
        {
            ScheduleJob job = new ScheduleJob();
            job.setJobName(jobName);
            job.setJobGroup(DI_JOB_GROUP);
            job.setInvokeTarget(invokeTarget);
            job.setCronExpression(cron);
            job.setMisfirePolicy(ScheduleConstants.MISFIRE_DO_NOTHING);
            job.setConcurrent("1");
            job.setStatus(enabled ? "0" : "1");
            job.setCreateBy(operator);
            job.setRemark("数据调度自动注册: " + event.getDispatchName());
            sysJobService.insertJob(job);
            // insertJob 以 PAUSE 建任务；启用态调度需显式恢复，令运行态与调度状态一致
            if (enabled)
            {
                sysJobService.resumeJob(job);
            }
            return;
        }

        // 只改真正变化的字段：cron 没动就不重建触发器，省掉一次 DB update 和一次 Quartz 重排
        boolean dirty = false;
        if (!invokeTarget.equals(exist.getInvokeTarget()))
        {
            exist.setInvokeTarget(invokeTarget);
            dirty = true;
        }
        if (!cron.equals(exist.getCronExpression()))
        {
            exist.setCronExpression(cron);
            dirty = true;
        }
        String targetStatus = enabled ? "0" : "1";
        if (!targetStatus.equals(exist.getStatus()))
        {
            exist.setStatus(targetStatus);
            dirty = true;
        }
        if (!dirty)
        {
            return;
        }
        exist.setUpdateBy(operator);
        sysJobService.updateJob(exist);
    }

    /** 调度单删除后摘除对应任务 */
    private void removeJob(Long dispatchId) throws Exception
    {
        ScheduleJob exist = sysJobService.selectJobByGroupAndName(DI_JOB_GROUP, jobNameOf(dispatchId));
        if (exist != null)
        {
            sysJobService.deleteJob(exist);
        }
    }

    private String jobNameOf(Long dispatchId)
    {
        return DI_JOB_GROUP + "_" + dispatchId;
    }
}