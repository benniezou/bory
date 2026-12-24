package com.bory.scm.supplier.performance.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_performance_rule")
public class ScmSupplierPerformanceRule
{
    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String ruleCode;
    private String ruleName;
    private Integer versionNo;
    private String assessmentScope;
    private String businessScopeCode;
    private String assessmentCycle;
    private BigDecimal minimumCompleteness;
    @TableField("allow_partial_assessment")
    private Integer allowPartialAssessment;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireAt;
    private String ruleStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;
    private Long createdBy;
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
    public String getBusinessScopeCode() { return businessScopeCode; }
    public void setBusinessScopeCode(String businessScopeCode) { this.businessScopeCode = businessScopeCode; }
    public String getAssessmentCycle() { return assessmentCycle; }
    public void setAssessmentCycle(String assessmentCycle) { this.assessmentCycle = assessmentCycle; }
    public BigDecimal getMinimumCompleteness() { return minimumCompleteness; }
    public void setMinimumCompleteness(BigDecimal minimumCompleteness) { this.minimumCompleteness = minimumCompleteness; }
    public Integer getAllowPartialAssessment() { return allowPartialAssessment; }
    public void setAllowPartialAssessment(Integer allowPartialAssessment) { this.allowPartialAssessment = allowPartialAssessment; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public String getRuleStatus() { return ruleStatus; }
    public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
