package com.bory.sop.domain.event;

import java.util.Date;

/**
 * SOP 版本生命周期事件（§6.1 T1 步骤 10 / §10.8 Outbox 口径）。
 * <p>事件名：SOP_VERSION_PUBLISHED / SOP_VERSION_SUSPENDED / SOP_VERSION_RETIRED。
 * 消费侧（通知、影响分析、规则 STALE 标记、签收过期）全部异步，绝不进发布事务（G08）。</p>
 * <p>自裁说明：SOP 域 14 张表不含 Outbox 表，事件经 {@code BoryDomainEventBus} 门面发布
 * （棘轮 §6 纪律：新模块禁用容器直发发布器），T3 签收过期另有定时任务兜底双保险。</p>
 */
public class SopVersionLifecycleEvent
{
    private final String eventName;

    private final Long sopId;

    private final Long versionId;

    private final Long operatorId;

    private final Date occurredAt;

    public SopVersionLifecycleEvent(String eventName, Long sopId, Long versionId, Long operatorId, Date occurredAt)
    {
        this.eventName = eventName;
        this.sopId = sopId;
        this.versionId = versionId;
        this.operatorId = operatorId;
        this.occurredAt = occurredAt == null ? null : new Date(occurredAt.getTime());
    }

    public String getEventName()
    {
        return eventName;
    }

    public Long getSopId()
    {
        return sopId;
    }

    public Long getVersionId()
    {
        return versionId;
    }

    public Long getOperatorId()
    {
        return operatorId;
    }

    public Date getOccurredAt()
    {
        return occurredAt == null ? null : new Date(occurredAt.getTime());
    }
}
