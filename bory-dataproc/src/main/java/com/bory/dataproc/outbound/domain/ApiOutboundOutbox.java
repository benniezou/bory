package com.bory.dataproc.outbound.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 事务性 Outbox api_outbound_outbox：替代「写表 + 发 MQ/调接口」的双写。
 *
 * <p>与任务行同一事务落库，投递失败只影响事件，不影响外呼本体。
 *
 * @author bory
 */
@TableName("api_outbound_outbox")
public class ApiOutboundOutbox implements Serializable
{
    /** 雪花主键 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** = 任务主键；Outbox 只放元数据，回调方拿它回查 */
    private Long taskId;

    /** TASK_CREATED/RETRY_SCHEDULED/DLQ_MOVED */
    private String eventType;

    /** 只放元数据（host/tenant/attempt），绝不放 body 与凭据 */
    private String payloadJson;

    /** NEW/PUBLISHED/FAILED/SKIPPED */
    private String status = "NEW";

    /** 投递尝试次数 */
    private Integer publishAttempt = 0;

    /** PUBLISHING 租约到期时刻：到期后可被其他实例抢占；历史 PUBLISHING 行为 NULL 时视为已过期 */
    private Date leaseUntil;

    /** PUBLISHING 租约持有者：仅用于排障归因与 fencing 辅助，所有权以 publish_attempt 为准 */
    private String leaseOwner;

    /** 下次投递时刻 */
    private Date nextAttemptTime;

    /** 成功投递时刻 */
    private Date publishTime;

    /** 最近一次投递失败原因（截断） */
    private String lastError;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private Date gmtCreate;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getTaskId()
    {
        return taskId;
    }

    public void setTaskId(Long taskId)
    {
        this.taskId = taskId;
    }

    public String getEventType()
    {
        return eventType;
    }

    public void setEventType(String eventType)
    {
        this.eventType = eventType;
    }

    public String getPayloadJson()
    {
        return payloadJson;
    }

    public void setPayloadJson(String payloadJson)
    {
        this.payloadJson = payloadJson;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Integer getPublishAttempt()
    {
        return publishAttempt;
    }

    public void setPublishAttempt(Integer publishAttempt)
    {
        this.publishAttempt = publishAttempt;
    }

    public Date getLeaseUntil()
    {
        return leaseUntil;
    }

    public void setLeaseUntil(Date leaseUntil)
    {
        this.leaseUntil = leaseUntil;
    }

    public String getLeaseOwner()
    {
        return leaseOwner;
    }

    public void setLeaseOwner(String leaseOwner)
    {
        this.leaseOwner = leaseOwner;
    }

    public Date getNextAttemptTime()
    {
        return nextAttemptTime;
    }

    public void setNextAttemptTime(Date nextAttemptTime)
    {
        this.nextAttemptTime = nextAttemptTime;
    }

    public Date getPublishTime()
    {
        return publishTime;
    }

    public void setPublishTime(Date publishTime)
    {
        this.publishTime = publishTime;
    }

    public String getLastError()
    {
        return lastError;
    }

    public void setLastError(String lastError)
    {
        this.lastError = lastError;
    }

    public Date getGmtCreate()
    {
        return gmtCreate;
    }

    public void setGmtCreate(Date gmtCreate)
    {
        this.gmtCreate = gmtCreate;
    }

private static final long serialVersionUID = 1L;
}
