package com.bory.qms.hold.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 质量冻结/释放审计事件，对应数据库表 qm_quality_hold_event
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_quality_hold_event")
public class QualityHoldEvent implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 质量冻结记录ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long holdId;

    /** 冻结事件编号/幂等键 */
    private String eventNo;

    /** 事件类型：HOLD/RELEASE/ADJUST/CANCEL */
    private String eventType;

    /** 本次变更数量 */
    private BigDecimal eventQty;

    /** 变更前冻结数量 */
    private BigDecimal beforeHeldQty;

    /** 变更后冻结数量 */
    private BigDecimal afterHeldQty;

    /** 变更原因 */
    private String reason;

    /** 操作人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 质量授权人ID；RELEASE必须有值 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long authorizedBy;

    /** 授权时间 */
    private Date authorizedAt;

    /** 来源系统事件幂等键 */
    private String sourceEventKey;

    /** 创建时间 */
    private Date createdAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getHoldId()
    {
        return holdId;
    }

    public void setHoldId(Long holdId)
    {
        this.holdId = holdId;
    }

    public String getEventNo()
    {
        return eventNo;
    }

    public void setEventNo(String eventNo)
    {
        this.eventNo = eventNo;
    }

    public String getEventType()
    {
        return eventType;
    }

    public void setEventType(String eventType)
    {
        this.eventType = eventType;
    }

    public BigDecimal getEventQty()
    {
        return eventQty;
    }

    public void setEventQty(BigDecimal eventQty)
    {
        this.eventQty = eventQty;
    }

    public BigDecimal getBeforeHeldQty()
    {
        return beforeHeldQty;
    }

    public void setBeforeHeldQty(BigDecimal beforeHeldQty)
    {
        this.beforeHeldQty = beforeHeldQty;
    }

    public BigDecimal getAfterHeldQty()
    {
        return afterHeldQty;
    }

    public void setAfterHeldQty(BigDecimal afterHeldQty)
    {
        this.afterHeldQty = afterHeldQty;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }

    public Long getOperatorId()
    {
        return operatorId;
    }

    public void setOperatorId(Long operatorId)
    {
        this.operatorId = operatorId;
    }

    public Long getAuthorizedBy()
    {
        return authorizedBy;
    }

    public void setAuthorizedBy(Long authorizedBy)
    {
        this.authorizedBy = authorizedBy;
    }

    public Date getAuthorizedAt()
    {
        return authorizedAt;
    }

    public void setAuthorizedAt(Date authorizedAt)
    {
        this.authorizedAt = authorizedAt;
    }

    public String getSourceEventKey()
    {
        return sourceEventKey;
    }

    public void setSourceEventKey(String sourceEventKey)
    {
        this.sourceEventKey = sourceEventKey;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }
}
