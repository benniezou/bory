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
 * SCM 风险评估指标明细（表 scm_supplier_risk_assessment_item）。
 */
@TableName("scm_supplier_risk_assessment_item")
public class ScmSupplierRiskAssessmentItem implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long assessmentId;
    private String dimensionCode;
    private String metricCode;
    private String metricName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal actualValue;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal targetValue;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal metricScore;
    private BigDecimal weightSnapshot;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal weightedScore;
    private String dataStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceSystem;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceReferenceId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceVersion;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String metricSnapshot;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
    public String getDimensionCode() { return dimensionCode; }
    public void setDimensionCode(String dimensionCode) { this.dimensionCode = dimensionCode; }
    public String getMetricCode() { return metricCode; }
    public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
    public String getMetricName() { return metricName; }
    public void setMetricName(String metricName) { this.metricName = metricName; }
    public BigDecimal getActualValue() { return actualValue; }
    public void setActualValue(BigDecimal actualValue) { this.actualValue = actualValue; }
    public BigDecimal getTargetValue() { return targetValue; }
    public void setTargetValue(BigDecimal targetValue) { this.targetValue = targetValue; }
    public BigDecimal getMetricScore() { return metricScore; }
    public void setMetricScore(BigDecimal metricScore) { this.metricScore = metricScore; }
    public BigDecimal getWeightSnapshot() { return weightSnapshot; }
    public void setWeightSnapshot(BigDecimal weightSnapshot) { this.weightSnapshot = weightSnapshot; }
    public BigDecimal getWeightedScore() { return weightedScore; }
    public void setWeightedScore(BigDecimal weightedScore) { this.weightedScore = weightedScore; }
    public String getDataStatus() { return dataStatus; }
    public void setDataStatus(String dataStatus) { this.dataStatus = dataStatus; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceReferenceId() { return sourceReferenceId; }
    public void setSourceReferenceId(String sourceReferenceId) { this.sourceReferenceId = sourceReferenceId; }
    public String getSourceVersion() { return sourceVersion; }
    public void setSourceVersion(String sourceVersion) { this.sourceVersion = sourceVersion; }
    public String getMetricSnapshot() { return metricSnapshot; }
    public void setMetricSnapshot(String metricSnapshot) { this.metricSnapshot = metricSnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
