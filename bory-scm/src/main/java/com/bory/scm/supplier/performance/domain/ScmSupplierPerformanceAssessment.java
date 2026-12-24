package com.bory.scm.supplier.performance.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_performance_assessment")
public class ScmSupplierPerformanceAssessment
{
    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String assessmentCode;
    private Long supplierId;
    private String assessmentScope;
    private String businessScopeCode;
    private String assessmentCycle;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodStart;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodEnd;
    private Long ruleId;
    private Integer ruleVersionNo;
    private BigDecimal qualityScore;
    private BigDecimal deliveryScore;
    private BigDecimal costScore;
    private BigDecimal serviceScore;
    private BigDecimal cooperationScore;
    private BigDecimal totalScore;
    private String performanceGrade;
    private BigDecimal dataCompleteness;
    private Integer includedMetricCount;
    private Integer excludedMetricCount;
    private Long previousAssessmentId;
    private String assessmentStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime assessedAt;
    private Long reviewedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime confirmedAt;
    @TableField("is_voided")
    private Integer isVoided;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAssessmentCode() { return assessmentCode; }
    public void setAssessmentCode(String assessmentCode) { this.assessmentCode = assessmentCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getAssessmentScope() { return assessmentScope; }
    public void setAssessmentScope(String assessmentScope) { this.assessmentScope = assessmentScope; }
    public String getBusinessScopeCode() { return businessScopeCode; }
    public void setBusinessScopeCode(String businessScopeCode) { this.businessScopeCode = businessScopeCode; }
    public String getAssessmentCycle() { return assessmentCycle; }
    public void setAssessmentCycle(String assessmentCycle) { this.assessmentCycle = assessmentCycle; }
    public LocalDate getPeriodStart() { return periodStart; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }
    public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public Integer getRuleVersionNo() { return ruleVersionNo; }
    public void setRuleVersionNo(Integer ruleVersionNo) { this.ruleVersionNo = ruleVersionNo; }
    public BigDecimal getQualityScore() { return qualityScore; }
    public void setQualityScore(BigDecimal qualityScore) { this.qualityScore = qualityScore; }
    public BigDecimal getDeliveryScore() { return deliveryScore; }
    public void setDeliveryScore(BigDecimal deliveryScore) { this.deliveryScore = deliveryScore; }
    public BigDecimal getCostScore() { return costScore; }
    public void setCostScore(BigDecimal costScore) { this.costScore = costScore; }
    public BigDecimal getServiceScore() { return serviceScore; }
    public void setServiceScore(BigDecimal serviceScore) { this.serviceScore = serviceScore; }
    public BigDecimal getCooperationScore() { return cooperationScore; }
    public void setCooperationScore(BigDecimal cooperationScore) { this.cooperationScore = cooperationScore; }
    public BigDecimal getTotalScore() { return totalScore; }
    public void setTotalScore(BigDecimal totalScore) { this.totalScore = totalScore; }
    public String getPerformanceGrade() { return performanceGrade; }
    public void setPerformanceGrade(String performanceGrade) { this.performanceGrade = performanceGrade; }
    public BigDecimal getDataCompleteness() { return dataCompleteness; }
    public void setDataCompleteness(BigDecimal dataCompleteness) { this.dataCompleteness = dataCompleteness; }
    public Integer getIncludedMetricCount() { return includedMetricCount; }
    public void setIncludedMetricCount(Integer includedMetricCount) { this.includedMetricCount = includedMetricCount; }
    public Integer getExcludedMetricCount() { return excludedMetricCount; }
    public void setExcludedMetricCount(Integer excludedMetricCount) { this.excludedMetricCount = excludedMetricCount; }
    public Long getPreviousAssessmentId() { return previousAssessmentId; }
    public void setPreviousAssessmentId(Long previousAssessmentId) { this.previousAssessmentId = previousAssessmentId; }
    public String getAssessmentStatus() { return assessmentStatus; }
    public void setAssessmentStatus(String assessmentStatus) { this.assessmentStatus = assessmentStatus; }
    public LocalDateTime getAssessedAt() { return assessedAt; }
    public void setAssessedAt(LocalDateTime assessedAt) { this.assessedAt = assessedAt; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public Integer getIsVoided() { return isVoided; }
    public void setIsVoided(Integer isVoided) { this.isVoided = isVoided; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
