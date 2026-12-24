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
 * SCM 风险事件与评估关联（表 scm_supplier_risk_event_assessment_rel）。
 */
@TableName("scm_supplier_risk_event_assessment_rel")
public class ScmSupplierRiskEventAssessmentRel implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long riskEventId;
    private Long assessmentId;
    private String relationType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal contributionScore;
    private Integer includedFlag;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String exclusionReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRiskEventId() { return riskEventId; }
    public void setRiskEventId(Long riskEventId) { this.riskEventId = riskEventId; }
    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public BigDecimal getContributionScore() { return contributionScore; }
    public void setContributionScore(BigDecimal contributionScore) { this.contributionScore = contributionScore; }
    public Integer getIncludedFlag() { return includedFlag; }
    public void setIncludedFlag(Integer includedFlag) { this.includedFlag = includedFlag; }
    public String getExclusionReason() { return exclusionReason; }
    public void setExclusionReason(String exclusionReason) { this.exclusionReason = exclusionReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
