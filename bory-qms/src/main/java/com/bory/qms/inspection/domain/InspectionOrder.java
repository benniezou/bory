package com.bory.qms.inspection.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验执行单/复检轮次，对应数据库表 qm_inspection_order
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_order")
public class InspectionOrder implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验执行单号 */
    private String inspectionNo;

    /** 检验任务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId;

    /** 执行次数/复检轮次 */
    private Integer attemptNo;

    /** 被复检的上一次检验单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reinspectionOfOrderId;

    /** 状态：IN_PROGRESS/SUBMITTED/CONFIRMED/CANCELLED */
    private String orderStatus;

    /** 总判定：PENDING/PASS/FAIL/CONCESSION */
    private String overallResult;

    /** 实际检验数量 */
    private BigDecimal inspectedQty;

    /** 实际抽样数量 */
    private Integer sampledQty;

    /** 合格数量 */
    private BigDecimal passQty;

    /** 不合格数量 */
    private BigDecimal failQty;

    /** 检验人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectorId;

    /** 检验执行时间 */
    private Date inspectedAt;

    /** 提交时间 */
    private Date submittedAt;

    /** 质量确认人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long confirmedBy;

    /** 质量确认时间 */
    private Date confirmedAt;

    /** 检验结论 */
    private String conclusion;

    /** 复检原因 */
    private String reinspectionReason;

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

    public String getInspectionNo()
    {
        return inspectionNo;
    }

    public void setInspectionNo(String inspectionNo)
    {
        this.inspectionNo = inspectionNo;
    }

    public Long getTaskId()
    {
        return taskId;
    }

    public void setTaskId(Long taskId)
    {
        this.taskId = taskId;
    }

    public Integer getAttemptNo()
    {
        return attemptNo;
    }

    public void setAttemptNo(Integer attemptNo)
    {
        this.attemptNo = attemptNo;
    }

    public Long getReinspectionOfOrderId()
    {
        return reinspectionOfOrderId;
    }

    public void setReinspectionOfOrderId(Long reinspectionOfOrderId)
    {
        this.reinspectionOfOrderId = reinspectionOfOrderId;
    }

    public String getOrderStatus()
    {
        return orderStatus;
    }

    public void setOrderStatus(String orderStatus)
    {
        this.orderStatus = orderStatus;
    }

    public String getOverallResult()
    {
        return overallResult;
    }

    public void setOverallResult(String overallResult)
    {
        this.overallResult = overallResult;
    }

    public BigDecimal getInspectedQty()
    {
        return inspectedQty;
    }

    public void setInspectedQty(BigDecimal inspectedQty)
    {
        this.inspectedQty = inspectedQty;
    }

    public Integer getSampledQty()
    {
        return sampledQty;
    }

    public void setSampledQty(Integer sampledQty)
    {
        this.sampledQty = sampledQty;
    }

    public BigDecimal getPassQty()
    {
        return passQty;
    }

    public void setPassQty(BigDecimal passQty)
    {
        this.passQty = passQty;
    }

    public BigDecimal getFailQty()
    {
        return failQty;
    }

    public void setFailQty(BigDecimal failQty)
    {
        this.failQty = failQty;
    }

    public Long getInspectorId()
    {
        return inspectorId;
    }

    public void setInspectorId(Long inspectorId)
    {
        this.inspectorId = inspectorId;
    }

    public Date getInspectedAt()
    {
        return inspectedAt;
    }

    public void setInspectedAt(Date inspectedAt)
    {
        this.inspectedAt = inspectedAt;
    }

    public Date getSubmittedAt()
    {
        return submittedAt;
    }

    public void setSubmittedAt(Date submittedAt)
    {
        this.submittedAt = submittedAt;
    }

    public Long getConfirmedBy()
    {
        return confirmedBy;
    }

    public void setConfirmedBy(Long confirmedBy)
    {
        this.confirmedBy = confirmedBy;
    }

    public Date getConfirmedAt()
    {
        return confirmedAt;
    }

    public void setConfirmedAt(Date confirmedAt)
    {
        this.confirmedAt = confirmedAt;
    }

    public String getConclusion()
    {
        return conclusion;
    }

    public void setConclusion(String conclusion)
    {
        this.conclusion = conclusion;
    }

    public String getReinspectionReason()
    {
        return reinspectionReason;
    }

    public void setReinspectionReason(String reinspectionReason)
    {
        this.reinspectionReason = reinspectionReason;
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
