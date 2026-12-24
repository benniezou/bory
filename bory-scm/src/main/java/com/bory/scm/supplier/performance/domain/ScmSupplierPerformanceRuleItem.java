package com.bory.scm.supplier.performance.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_performance_rule_item")
public class ScmSupplierPerformanceRuleItem
{
    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long ruleId;
    private String dimensionCode;
    private String metricCode;
    private String metricName;
    private BigDecimal metricWeight;
    private String scoringMethod;
    private BigDecimal targetValue;
    private BigDecimal warningThreshold;
    private BigDecimal qualifiedThreshold;
    private BigDecimal excellentThreshold;
    private String dataSource;
    private String sourceMetricCode;
    private String missingStrategy;
    @TableField("is_enabled")
    private Integer isEnabled;
    private Integer sortOrder;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public String getDimensionCode() { return dimensionCode; }
    public void setDimensionCode(String dimensionCode) { this.dimensionCode = dimensionCode; }
    public String getMetricCode() { return metricCode; }
    public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
    public String getMetricName() { return metricName; }
    public void setMetricName(String metricName) { this.metricName = metricName; }
    public BigDecimal getMetricWeight() { return metricWeight; }
    public void setMetricWeight(BigDecimal metricWeight) { this.metricWeight = metricWeight; }
    public String getScoringMethod() { return scoringMethod; }
    public void setScoringMethod(String scoringMethod) { this.scoringMethod = scoringMethod; }
    public BigDecimal getTargetValue() { return targetValue; }
    public void setTargetValue(BigDecimal targetValue) { this.targetValue = targetValue; }
    public BigDecimal getWarningThreshold() { return warningThreshold; }
    public void setWarningThreshold(BigDecimal warningThreshold) { this.warningThreshold = warningThreshold; }
    public BigDecimal getQualifiedThreshold() { return qualifiedThreshold; }
    public void setQualifiedThreshold(BigDecimal qualifiedThreshold) { this.qualifiedThreshold = qualifiedThreshold; }
    public BigDecimal getExcellentThreshold() { return excellentThreshold; }
    public void setExcellentThreshold(BigDecimal excellentThreshold) { this.excellentThreshold = excellentThreshold; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public String getSourceMetricCode() { return sourceMetricCode; }
    public void setSourceMetricCode(String sourceMetricCode) { this.sourceMetricCode = sourceMetricCode; }
    public String getMissingStrategy() { return missingStrategy; }
    public void setMissingStrategy(String missingStrategy) { this.missingStrategy = missingStrategy; }
    public Integer getIsEnabled() { return isEnabled; }
    public void setIsEnabled(Integer isEnabled) { this.isEnabled = isEnabled; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
