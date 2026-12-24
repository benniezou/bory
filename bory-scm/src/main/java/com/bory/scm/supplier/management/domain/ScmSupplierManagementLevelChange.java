package com.bory.scm.supplier.management.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_management_level_change")
public class ScmSupplierManagementLevelChange
{
    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String changeCode;
    private Long supplierId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String previousLevelCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String recommendedLevelCode;
    private String proposedLevelCode;
    private Long performanceAssessmentId;
    private Long riskAssessmentId;
    private String changeReason;
    private String changeStatus;
    @TableField("approval_required")
    private Integer approvalRequired;
    private Long applicantId;
    private Long reviewedBy;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getChangeCode() { return changeCode; }
    public void setChangeCode(String changeCode) { this.changeCode = changeCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getPreviousLevelCode() { return previousLevelCode; }
    public void setPreviousLevelCode(String previousLevelCode) { this.previousLevelCode = previousLevelCode; }
    public String getRecommendedLevelCode() { return recommendedLevelCode; }
    public void setRecommendedLevelCode(String recommendedLevelCode) { this.recommendedLevelCode = recommendedLevelCode; }
    public String getProposedLevelCode() { return proposedLevelCode; }
    public void setProposedLevelCode(String proposedLevelCode) { this.proposedLevelCode = proposedLevelCode; }
    public Long getPerformanceAssessmentId() { return performanceAssessmentId; }
    public void setPerformanceAssessmentId(Long performanceAssessmentId) { this.performanceAssessmentId = performanceAssessmentId; }
    public Long getRiskAssessmentId() { return riskAssessmentId; }
    public void setRiskAssessmentId(Long riskAssessmentId) { this.riskAssessmentId = riskAssessmentId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getChangeStatus() { return changeStatus; }
    public void setChangeStatus(String changeStatus) { this.changeStatus = changeStatus; }
    public Integer getApprovalRequired() { return approvalRequired; }
    public void setApprovalRequired(Integer approvalRequired) { this.approvalRequired = approvalRequired; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
