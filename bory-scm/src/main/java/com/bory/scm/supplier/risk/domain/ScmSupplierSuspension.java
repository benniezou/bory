package com.bory.scm.supplier.risk.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商暂停管理（表 scm_supplier_suspension）。
 */
@TableName("scm_supplier_suspension")
public class ScmSupplierSuspension implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String suspensionCode;
    private Long supplierId;
    private String suspensionScope;
    private String targetType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long targetId;
    private String suspensionReasonType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long riskEventId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long riskAssessmentId;
    private String suspensionStatus;
    private Integer approvalRequired;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long approvedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime suspendedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime plannedRestoreAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime reinstatedAt;
    private String suspensionReason;
    private Long createdBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSuspensionCode() { return suspensionCode; }
    public void setSuspensionCode(String suspensionCode) { this.suspensionCode = suspensionCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSuspensionScope() { return suspensionScope; }
    public void setSuspensionScope(String suspensionScope) { this.suspensionScope = suspensionScope; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getSuspensionReasonType() { return suspensionReasonType; }
    public void setSuspensionReasonType(String suspensionReasonType) { this.suspensionReasonType = suspensionReasonType; }
    public Long getRiskEventId() { return riskEventId; }
    public void setRiskEventId(Long riskEventId) { this.riskEventId = riskEventId; }
    public Long getRiskAssessmentId() { return riskAssessmentId; }
    public void setRiskAssessmentId(Long riskAssessmentId) { this.riskAssessmentId = riskAssessmentId; }
    public String getSuspensionStatus() { return suspensionStatus; }
    public void setSuspensionStatus(String suspensionStatus) { this.suspensionStatus = suspensionStatus; }
    public Integer getApprovalRequired() { return approvalRequired; }
    public void setApprovalRequired(Integer approvalRequired) { this.approvalRequired = approvalRequired; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public LocalDateTime getSuspendedAt() { return suspendedAt; }
    public void setSuspendedAt(LocalDateTime suspendedAt) { this.suspendedAt = suspendedAt; }
    public LocalDateTime getPlannedRestoreAt() { return plannedRestoreAt; }
    public void setPlannedRestoreAt(LocalDateTime plannedRestoreAt) { this.plannedRestoreAt = plannedRestoreAt; }
    public LocalDateTime getReinstatedAt() { return reinstatedAt; }
    public void setReinstatedAt(LocalDateTime reinstatedAt) { this.reinstatedAt = reinstatedAt; }
    public String getSuspensionReason() { return suspensionReason; }
    public void setSuspensionReason(String suspensionReason) { this.suspensionReason = suspensionReason; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
