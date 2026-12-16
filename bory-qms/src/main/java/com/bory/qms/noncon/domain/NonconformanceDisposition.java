package com.bory.qms.noncon.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 不合格评审及处置决定，对应数据库表 qm_nonconformance_disposition
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_nonconformance_disposition")
public class NonconformanceDisposition implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 不合格单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ncrId;

    /** 处理方式：RETURN/REWORK/REPAIR/SCRAP/USE_AS_IS/SORTING */
    private String dispositionType;

    /** 本处理方案涉及数量 */
    private BigDecimal dispositionQty;

    /** 处理理由 */
    private String decisionReason;

    /** 状态：PENDING/APPROVED/REJECTED/EXECUTING/COMPLETED/CANCELLED */
    private String decisionStatus;

    /** 申请人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long requestedBy;

    /** 申请时间 */
    private Date requestedAt;

    /** 质量授权审批人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long approvedBy;

    /** 审批时间 */
    private Date approvedAt;

    /** 审批意见 */
    private String approvalRemark;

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

    public Long getNcrId()
    {
        return ncrId;
    }

    public void setNcrId(Long ncrId)
    {
        this.ncrId = ncrId;
    }

    public String getDispositionType()
    {
        return dispositionType;
    }

    public void setDispositionType(String dispositionType)
    {
        this.dispositionType = dispositionType;
    }

    public BigDecimal getDispositionQty()
    {
        return dispositionQty;
    }

    public void setDispositionQty(BigDecimal dispositionQty)
    {
        this.dispositionQty = dispositionQty;
    }

    public String getDecisionReason()
    {
        return decisionReason;
    }

    public void setDecisionReason(String decisionReason)
    {
        this.decisionReason = decisionReason;
    }

    public String getDecisionStatus()
    {
        return decisionStatus;
    }

    public void setDecisionStatus(String decisionStatus)
    {
        this.decisionStatus = decisionStatus;
    }

    public Long getRequestedBy()
    {
        return requestedBy;
    }

    public void setRequestedBy(Long requestedBy)
    {
        this.requestedBy = requestedBy;
    }

    public Date getRequestedAt()
    {
        return requestedAt;
    }

    public void setRequestedAt(Date requestedAt)
    {
        this.requestedAt = requestedAt;
    }

    public Long getApprovedBy()
    {
        return approvedBy;
    }

    public void setApprovedBy(Long approvedBy)
    {
        this.approvedBy = approvedBy;
    }

    public Date getApprovedAt()
    {
        return approvedAt;
    }

    public void setApprovedAt(Date approvedAt)
    {
        this.approvedAt = approvedAt;
    }

    public String getApprovalRemark()
    {
        return approvalRemark;
    }

    public void setApprovalRemark(String approvalRemark)
    {
        this.approvalRemark = approvalRemark;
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
