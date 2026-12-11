package com.bory.inventory.domain;

import java.io.Serializable;

/**
 * QMS 发件箱待消费事件（ERP 侧只读视图），对应数据库表 qm_integration_outbox
 *
 * @author bory
 * @date 2026-12-12
 */
public class QmsOutboxEvent implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long id;

    private String eventKey;

    private String eventType;

    private Long aggregateId;

    private String payloadJson;

    private String publishStatus;

    private Integer retryCount;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getEventKey()
    {
        return eventKey;
    }

    public void setEventKey(String eventKey)
    {
        this.eventKey = eventKey;
    }

    public String getEventType()
    {
        return eventType;
    }

    public void setEventType(String eventType)
    {
        this.eventType = eventType;
    }

    public Long getAggregateId()
    {
        return aggregateId;
    }

    public void setAggregateId(Long aggregateId)
    {
        this.aggregateId = aggregateId;
    }

    public String getPayloadJson()
    {
        return payloadJson;
    }

    public void setPayloadJson(String payloadJson)
    {
        this.payloadJson = payloadJson;
    }

    public String getPublishStatus()
    {
        return publishStatus;
    }

    public void setPublishStatus(String publishStatus)
    {
        this.publishStatus = publishStatus;
    }

    public Integer getRetryCount()
    {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount)
    {
        this.retryCount = retryCount;
    }
}
