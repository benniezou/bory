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
 * SCM 风险评估规则（表 scm_supplier_risk_rule）。
 */
@TableName("scm_supplier_risk_rule")
public class ScmSupplierRiskRule implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String ruleCode;
    private String ruleName;
    private Integer versionNo;
    private String assessmentScope;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expireAt;
    private BigDecimal lowMaxScore;
    private BigDecimal mediumMaxScore;
    private BigDecimal highMaxScore;
    private BigDecimal criticalMinScore;
    private String ruleStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getAssessmentScope() { return assessmentScope; }
    public void setAssessmentScope(String assessmentScope) { this.assessmentScope = assessmentScope; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public BigDecimal getLowMaxScore() { return lowMaxScore; }
    public void setLowMaxScore(BigDecimal lowMaxScore) { this.lowMaxScore = lowMaxScore; }
    public BigDecimal getMediumMaxScore() { return mediumMaxScore; }
    public void setMediumMaxScore(BigDecimal mediumMaxScore) { this.mediumMaxScore = mediumMaxScore; }
    public BigDecimal getHighMaxScore() { return highMaxScore; }
    public void setHighMaxScore(BigDecimal highMaxScore) { this.highMaxScore = highMaxScore; }
    public BigDecimal getCriticalMinScore() { return criticalMinScore; }
    public void setCriticalMinScore(BigDecimal criticalMinScore) { this.criticalMinScore = criticalMinScore; }
    public String getRuleStatus() { return ruleStatus; }
    public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
