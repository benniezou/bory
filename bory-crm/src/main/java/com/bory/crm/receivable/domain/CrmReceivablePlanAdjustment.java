package com.bory.crm.receivable.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

@TableName("crm_receivable_plan_adjustment")
public class CrmReceivablePlanAdjustment extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("adjustment_no")
    private String adjustmentNo;

    @TableField(value = "receivable_plan_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long receivablePlanId;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField(value = "contract_change_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractChangeId;

    @TableField(value = "before_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal beforeAmount;

    @TableField(value = "after_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal afterAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "before_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate beforeDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "after_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate afterDate;

    @TableField(value = "adjust_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String adjustReason;

    @TableField(value = "adjust_status", updateStrategy = FieldStrategy.ALWAYS)
    private String adjustStatus;

    @TableField(value = "approved_by", updateStrategy = FieldStrategy.ALWAYS)
    private Long approvedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "approved_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;

    @TableField(value = "applied_by", updateStrategy = FieldStrategy.ALWAYS)
    private Long appliedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "applied_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime appliedAt;

    public String getAdjustmentNo() { return adjustmentNo; }
    public void setAdjustmentNo(String adjustmentNo) { this.adjustmentNo = adjustmentNo; }
    public Long getReceivablePlanId() { return receivablePlanId; }
    public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getContractChangeId() { return contractChangeId; }
    public void setContractChangeId(Long contractChangeId) { this.contractChangeId = contractChangeId; }
    public BigDecimal getBeforeAmount() { return beforeAmount; }
    public void setBeforeAmount(BigDecimal beforeAmount) { this.beforeAmount = beforeAmount; }
    public BigDecimal getAfterAmount() { return afterAmount; }
    public void setAfterAmount(BigDecimal afterAmount) { this.afterAmount = afterAmount; }
    public LocalDate getBeforeDate() { return beforeDate; }
    public void setBeforeDate(LocalDate beforeDate) { this.beforeDate = beforeDate; }
    public LocalDate getAfterDate() { return afterDate; }
    public void setAfterDate(LocalDate afterDate) { this.afterDate = afterDate; }
    public String getAdjustReason() { return adjustReason; }
    public void setAdjustReason(String adjustReason) { this.adjustReason = adjustReason; }
    public String getAdjustStatus() { return adjustStatus; }
    public void setAdjustStatus(String adjustStatus) { this.adjustStatus = adjustStatus; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public Long getAppliedBy() { return appliedBy; }
    public void setAppliedBy(Long appliedBy) { this.appliedBy = appliedBy; }
    public LocalDateTime getAppliedAt() { return appliedAt; }
    public void setAppliedAt(LocalDateTime appliedAt) { this.appliedAt = appliedAt; }
}
