package com.bory.pm.domain.event;

import java.time.LocalDateTime;

/**
 * 项目生命周期事件（A02-007 一期）。
 * <p>事件名：PROJECT_LIFECYCLE_{action}（CREATE/SUBMIT/PAUSE/RESUME/CANCEL/CLOSE/REOPEN）
 * 与 PROJECT_GATE_REVIEWED。</p>
 * <p>自裁说明：路线图 §B 口径「一期先发布事件、不急于建设所有订阅方」。PM 现状表不新增
 * Outbox 载体（26 张冻结口径外），事件经 {@code BoryDomainEventBus} 门面发布，
 * 消费侧全部异步、订阅方另轮建设；留痕仍以 pm_project_status_log / pm_gate_review 为准，
 * 事件仅作通知与联动触发（SOP 域同款先例）。</p>
 */
public class ProjectLifecycleEvent
{
    private final String eventName;

    private final Long projectId;

    private final String fromStatus;

    private final String toStatus;

    private final String action;

    private final String gateResult;

    private final Integer nextPhaseAllowed;

    private final Long operatorId;

    private final LocalDateTime occurredAt;

    private final String traceId;

    private ProjectLifecycleEvent(String eventName, Long projectId, String fromStatus, String toStatus,
            String action, String gateResult, Integer nextPhaseAllowed, Long operatorId,
            LocalDateTime occurredAt, String traceId)
    {
        this.eventName = eventName;
        this.projectId = projectId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.action = action;
        this.gateResult = gateResult;
        this.nextPhaseAllowed = nextPhaseAllowed;
        this.operatorId = operatorId;
        this.occurredAt = occurredAt;
        this.traceId = traceId;
    }

    public static ProjectLifecycleEvent statusChanged(Long projectId, String fromStatus, String toStatus,
            String action, Long operatorId, LocalDateTime occurredAt, String traceId)
    {
        return new ProjectLifecycleEvent("PROJECT_LIFECYCLE_" + action, projectId, fromStatus, toStatus,
                action, null, null, operatorId, occurredAt, traceId);
    }

    public static ProjectLifecycleEvent gateReviewed(Long projectId, String gateResult, Integer nextPhaseAllowed,
            Long operatorId, LocalDateTime occurredAt, String traceId)
    {
        return new ProjectLifecycleEvent("PROJECT_GATE_REVIEWED", projectId, null, null,
                null, gateResult, nextPhaseAllowed, operatorId, occurredAt, traceId);
    }

    public String getEventName()
    {
        return eventName;
    }

    public Long getProjectId()
    {
        return projectId;
    }

    public String getFromStatus()
    {
        return fromStatus;
    }

    public String getToStatus()
    {
        return toStatus;
    }

    public String getAction()
    {
        return action;
    }

    public String getGateResult()
    {
        return gateResult;
    }

    public Integer getNextPhaseAllowed()
    {
        return nextPhaseAllowed;
    }

    public Long getOperatorId()
    {
        return operatorId;
    }

    public LocalDateTime getOccurredAt()
    {
        return occurredAt;
    }

    public String getTraceId()
    {
        return traceId;
    }
}
