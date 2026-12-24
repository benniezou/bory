package com.bory.qms.outbox.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * QMS与ERP跨模块事务事件发件箱，对应数据库表 qm_integration_outbox
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_integration_outbox")
public class IntegrationOutbox implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 全局事件幂等键 */
    private String eventKey;

    /** 事件类型：QUALITY_HOLD/QUALITY_RELEASE/INSPECTION_RESULT等 */
    private String eventType;

    /** 聚合业务类型 */
    private String aggregateType;

    /** 聚合业务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long aggregateId;

    /** 目标系统/模块 */
    private String targetSystem;

    /** 事件内容JSON，ID必须按字符串序列化 */
    private String payloadJson;

    /** 状态：PENDING/PROCESSING/SUCCESS/FAILED/DEAD（重试触顶的终态，见 N-182） */
    private String publishStatus;

    /** 重试次数 */
    private Integer retryCount;

    /** 下次重试时间 */
    private Date nextRetryAt;

    /** 成功发布时间 */
    private Date publishedAt;

    /** 最近一次失败信息 */
    private String lastError;

    /** 创建时间 */
    private Date createdAt;

    /** 更新时间 */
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

    public String getTargetSystem()
    {
        return targetSystem;
    }

    public void setTargetSystem(String targetSystem)
    {
        this.targetSystem = targetSystem;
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

    public Date getNextRetryAt()
    {
        return nextRetryAt;
    }

    public void setNextRetryAt(Date nextRetryAt)
    {
        this.nextRetryAt = nextRetryAt;
    }

    public Date getPublishedAt()
    {
        return publishedAt;
    }

    public void setPublishedAt(Date publishedAt)
    {
        this.publishedAt = publishedAt;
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
