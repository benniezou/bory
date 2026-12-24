package com.bory.scm.supplier.risk.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商风险评估（表 scm_supplier_risk_assessment）。
 */
@TableName("scm_supplier_risk_assessment")
public class ScmSupplierRiskAssessment implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String assessmentCode;
    private String targetType;
    private Long targetId;
    private Long supplierId;
    private Long ruleId;
    private Integer ruleVersionNo;
    private String assessmentType;
    private BigDecimal assessmentScore;
    private String riskLevel;
    private Integer hardTriggerFlag;
    private Integer hardTriggerCount;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long previousAssessmentId;
    private String assessmentSnapshot;
    private Integer snapshotSchemaVersion;
    private String snapshotDigest;
    private String assessmentStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime assessedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long confirmedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime confirmedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAssessmentCode() { return assessmentCode; }
    public void setAssessmentCode(String assessmentCode) { this.assessmentCode = assessmentCode; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public Integer getRuleVersionNo() { return ruleVersionNo; }
    public void setRuleVersionNo(Integer ruleVersionNo) { this.ruleVersionNo = ruleVersionNo; }
    public String getAssessmentType() { return assessmentType; }
    public void setAssessmentType(String assessmentType) { this.assessmentType = assessmentType; }
    public BigDecimal getAssessmentScore() { return assessmentScore; }
    public void setAssessmentScore(BigDecimal assessmentScore) { this.assessmentScore = assessmentScore; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public Integer getHardTriggerFlag() { return hardTriggerFlag; }
    public void setHardTriggerFlag(Integer hardTriggerFlag) { this.hardTriggerFlag = hardTriggerFlag; }
    public Integer getHardTriggerCount() { return hardTriggerCount; }
    public void setHardTriggerCount(Integer hardTriggerCount) { this.hardTriggerCount = hardTriggerCount; }
    public Long getPreviousAssessmentId() { return previousAssessmentId; }
    public void setPreviousAssessmentId(Long previousAssessmentId) { this.previousAssessmentId = previousAssessmentId; }
    public String getAssessmentSnapshot() { return assessmentSnapshot; }
    public void setAssessmentSnapshot(String assessmentSnapshot) { this.assessmentSnapshot = assessmentSnapshot; }
    public Integer getSnapshotSchemaVersion() { return snapshotSchemaVersion; }
    public void setSnapshotSchemaVersion(Integer snapshotSchemaVersion) { this.snapshotSchemaVersion = snapshotSchemaVersion; }
    public String getSnapshotDigest() { return snapshotDigest; }
    public void setSnapshotDigest(String snapshotDigest) { this.snapshotDigest = snapshotDigest; }
    public String getAssessmentStatus() { return assessmentStatus; }
    public void setAssessmentStatus(String assessmentStatus) { this.assessmentStatus = assessmentStatus; }
    public LocalDateTime getAssessedAt() { return assessedAt; }
    public void setAssessedAt(LocalDateTime assessedAt) { this.assessedAt = assessedAt; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
