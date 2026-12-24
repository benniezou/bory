package com.bory.qms.outbox.domain;

import java.io.Serializable;
import java.util.Date;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 发件箱死信列表行（N-182 剩余项），对应 {@code qm_integration_outbox} 中触顶进入 DEAD 终态的事件。
 *
 * <p>有意不含 {@code payloadJson}：死信列表是批量出口，报文体里是别的模块的业务数据，
 * 整批外泄的风险远大于「看一眼原文」的排障收益——重投本身也不需要原文，行内容一个字节都不改。
 * {@code lastError} 保留，因为它是判断「这条能不能重投」的唯一依据。</p>
 *
 * @author bory
 * @date 2026-12-24
 */
public class OutboxDeadLetterVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 全局事件幂等键 */
    private String eventKey;

    /** 事件类型 */
    private String eventType;

    /** 聚合业务类型 */
    private String aggregateType;

    /** 聚合业务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long aggregateId;

    /** 状态，本出口固定为 DEAD */
    private String publishStatus;

    /** 已重试次数（触顶值） */
    private Integer retryCount;

    /** 最近一次失败信息，运维据此判断能否重投 */
    private String lastError;

    /** 入队时间 */
    private Date createdAt;

    /** 转入 DEAD 的时间 */
    private Date updatedAt;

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

    public String getAggregateType()
    {
        return aggregateType;
    }

    public void setAggregateType(String aggregateType)
    {
        this.aggregateType = aggregateType;
    }

    public Long getAggregateId()
    {
        return aggregateId;
    }

    public void setAggregateId(Long aggregateId)
    {
        this.aggregateId = aggregateId;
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

    public String getLastError()
    {
        return lastError;
    }

    public void setLastError(String lastError)
    {
        this.lastError = lastError;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt()
    {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt)
    {
        this.updatedAt = updatedAt;
    }
}
