package com.bory.crm.contract.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * CRM-04 合同变更主表（crm_contract_change）。
 */
@TableName("crm_contract_change")
public class CrmContractChange extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("change_no")
    private String changeNo;

    @TableField("contract_id")
    private Long contractId;

    @TableField(value = "change_seq", updateStrategy = FieldStrategy.ALWAYS)
    private Integer changeSeq;

    @TableField(value = "change_type", updateStrategy = FieldStrategy.ALWAYS)
    private String changeType;

    @TableField(value = "change_title", updateStrategy = FieldStrategy.ALWAYS)
    private String changeTitle;

    @TableField(value = "change_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String changeReason;

    @TableField(value = "contract_version_before", updateStrategy = FieldStrategy.ALWAYS)
    private Integer contractVersionBefore;

    @TableField(value = "contract_version_after", updateStrategy = FieldStrategy.ALWAYS)
    private Integer contractVersionAfter;

    @TableField(value = "old_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldAmount;

    @TableField(value = "new_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal newAmount;

    @TableField(value = "old_currency_code", updateStrategy = FieldStrategy.ALWAYS)
    private String oldCurrencyCode;

    @TableField(value = "new_currency_code", updateStrategy = FieldStrategy.ALWAYS)
    private String newCurrencyCode;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "effective_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate effectiveDate;

    @TableField(value = "change_status", updateStrategy = FieldStrategy.ALWAYS)
    private String changeStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "submitted_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime submittedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "approved_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;

    @TableField(value = "applied_by", updateStrategy = FieldStrategy.ALWAYS)
    private Long appliedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "applied_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime appliedAt;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Integer getChangeSeq() { return changeSeq; }
    public void setChangeSeq(Integer changeSeq) { this.changeSeq = changeSeq; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public String getChangeTitle() { return changeTitle; }
    public void setChangeTitle(String changeTitle) { this.changeTitle = changeTitle; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Integer getContractVersionBefore() { return contractVersionBefore; }
    public void setContractVersionBefore(Integer contractVersionBefore) { this.contractVersionBefore = contractVersionBefore; }
    public Integer getContractVersionAfter() { return contractVersionAfter; }
    public void setContractVersionAfter(Integer contractVersionAfter) { this.contractVersionAfter = contractVersionAfter; }
    public BigDecimal getOldAmount() { return oldAmount; }
    public void setOldAmount(BigDecimal oldAmount) { this.oldAmount = oldAmount; }
    public BigDecimal getNewAmount() { return newAmount; }
    public void setNewAmount(BigDecimal newAmount) { this.newAmount = newAmount; }
    public String getOldCurrencyCode() { return oldCurrencyCode; }
    public void setOldCurrencyCode(String oldCurrencyCode) { this.oldCurrencyCode = oldCurrencyCode; }
    public String getNewCurrencyCode() { return newCurrencyCode; }
    public void setNewCurrencyCode(String newCurrencyCode) { this.newCurrencyCode = newCurrencyCode; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public String getChangeStatus() { return changeStatus; }
    public void setChangeStatus(String changeStatus) { this.changeStatus = changeStatus; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public Long getAppliedBy() { return appliedBy; }
    public void setAppliedBy(Long appliedBy) { this.appliedBy = appliedBy; }
    public LocalDateTime getAppliedAt() { return appliedAt; }
    public void setAppliedAt(LocalDateTime appliedAt) { this.appliedAt = appliedAt; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
