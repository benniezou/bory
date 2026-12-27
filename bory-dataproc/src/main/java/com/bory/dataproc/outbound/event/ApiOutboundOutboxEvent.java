package com.bory.dataproc.outbound.event;

import java.io.Serializable;
import java.util.Date;

import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;

/**
 * 外呼 Outbox 事件投递快照：由 OutboxRelay 发布到 Spring 领域事件总线。
 *
 * <p>事件只携带标识与元数据（不重复解析凭据、不包含请求报文正文），监听方按 {@code taskId}
 * 回查任务/尝试表。实现不可变，避免同步/异步监听器消费期间被发送方修改。
 *
 * @author bory
 */
public class ApiOutboundOutboxEvent implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** api_outbound_outbox.id */
    private final Long eventId;

    /** 关联任务 api_outbound_task.task_id */
    private final Long taskId;

    /** TASK_SUBMITTED / TASK_RETRY_SCHEDULED / TASK_DEAD_LETTER 等 */
    private final String eventType;

    /** 事件载荷 JSON（仅标识与摘要） */
    private final String payloadJson;

    /** 本次成功发布对应的投递尝试序号 */
    private final Integer publishAttempt;

    /** 事件发布时间（应用时钟） */
    private final Date occurredAt;

    public ApiOutboundOutboxEvent(Long eventId, Long taskId, String eventType, String payloadJson,
                                  Integer publishAttempt, Date occurredAt)
    {
        this.eventId = eventId;
        this.taskId = taskId;
        this.eventType = eventType;
        this.payloadJson = payloadJson;
        this.publishAttempt = publishAttempt;
        this.occurredAt = occurredAt == null ? null : new Date(occurredAt.getTime());
    }

    public static ApiOutboundOutboxEvent from(ApiOutboundOutbox row)
    {
        return new ApiOutboundOutboxEvent(row.getId(), row.getTaskId(), row.getEventType(),
                row.getPayloadJson(), row.getPublishAttempt(), new Date());
    }

    public Long getEventId()
    {
        return eventId;
    }

    public Long getTaskId()
    {
        return taskId;
    }

    public String getEventType()
    {
        return eventType;
    }

    public String getPayloadJson()
    {
        return payloadJson;
    }

    public Integer getPublishAttempt()
    {
        return publishAttempt;
    }

    public Date getOccurredAt()
    {
        return occurredAt == null ? null : new Date(occurredAt.getTime());
    }
}
