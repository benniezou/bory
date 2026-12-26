package com.bory.qms.statuslog.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 质量业务状态变更审计日志，对应数据库表 qm_status_log
 *
 * 命名以 Qms 前缀区分，避免与 com.bory.common.support.domain.StatusLog 的 MyBatis 类型别名冲突
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_status_log")
public class QmsStatusLog implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 业务类型：TASK/INSPECTION_ORDER/NCR/HOLD/CAPA等 */
    private String businessType;

    /** 业务记录ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long businessId;

    /** 原状态 */
    private String fromStatus;

    /** 新状态 */
    private String toStatus;

    /** 状态变更原因 */
    private String changeReason;

    /** 操作人ID/系统账号ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 操作时间 */
    private Date operatedAt;

    /** 请求追踪ID */
    private String requestId;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public Long getBusinessId()
    {
        return businessId;
    }

    public void setBusinessId(Long businessId)
    {
        this.businessId = businessId;
    }

    public String getFromStatus()
    {
        return fromStatus;
    }

    public void setFromStatus(String fromStatus)
    {
        this.fromStatus = fromStatus;
    }

    public String getToStatus()
    {
        return toStatus;
    }

    public void setToStatus(String toStatus)
    {
        this.toStatus = toStatus;
    }

    public String getChangeReason()
    {
        return changeReason;
    }

    public void setChangeReason(String changeReason)
    {
        this.changeReason = changeReason;
    }

    public Long getOperatorId()
    {
        return operatorId;
    }

    public void setOperatorId(Long operatorId)
    {
        this.operatorId = operatorId;
    }

    public Date getOperatedAt()
    {
        return operatedAt;
    }

    public void setOperatedAt(Date operatedAt)
    {
        this.operatedAt = operatedAt;
    }

    public String getRequestId()
    {
        return requestId;
    }

    public void setRequestId(String requestId)
    {
        this.requestId = requestId;
    }
}
