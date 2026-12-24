package com.bory.dataproc.event;

import com.bory.dataproc.domain.DispatchInfo;

/**
 * 数据调度配置变更事件。
 *
 * <p>调度单保存/删除后由 dataproc 侧发布，Quartz 侧监听并落到 sys_job。
 * 走事件而不是直接注入 IScheduleJobService，是因为模块依赖方向只有 quartz → dataproc：
 * dataproc 反向 import quartz 会形成 Maven 反应堆循环，注解处理阶段直接失败。</p>
 *
 * <p>事件刻意只带同步调度所需的快照字段，不把 DispatchInfo 实体整体传出，
 * 避免监听方碰到延迟加载或后续字段变更的耦合。</p>
 *
 * @author bory
 */
public class DispatchScheduleEvent
{
    /** 变更动作：新增/修改后同步任务，删除后摘除任务 */
    public enum Action
    {
        UPSERT, DELETE
    }

    private final Action action;

    private final Long dispatchId;

    private final String dispatchName;

    private final String cronExpression;

    /** dat_dispatch.status：0 启用、1 暂停 */
    private final String status;

    /** 触发变更的操作人，非请求线程下可能为 null */
    private final String operator;

    private DispatchScheduleEvent(Action action, Long dispatchId, String dispatchName,
                                  String cronExpression, String status, String operator)
    {
        this.action = action;
        this.dispatchId = dispatchId;
        this.dispatchName = dispatchName;
        this.cronExpression = cronExpression;
        this.status = status;
        this.operator = operator;
    }

    /** 调度单新增或修改：cron 有效则注册/更新任务，否则摘除 */
    public static DispatchScheduleEvent upsert(DispatchInfo dispatch, String operator)
    {
        return new DispatchScheduleEvent(Action.UPSERT, dispatch.getId(), dispatch.getName(),
                dispatch.getCronExpression(), dispatch.getStatus(), operator);
    }

    /** 调度单删除：按 dispatchId 摘除对应任务 */
    public static DispatchScheduleEvent delete(Long dispatchId, String operator)
    {
        return new DispatchScheduleEvent(Action.DELETE, dispatchId, null, null, null, operator);
    }

    public Action getAction()
    {
        return action;
    }

    public Long getDispatchId()
    {
        return dispatchId;
    }

    public String getDispatchName()
    {
        return dispatchName;
    }

    public String getCronExpression()
    {
        return cronExpression;
    }

    public String getStatus()
    {
        return status;
    }

    public String getOperator()
    {
        return operator;
    }
}