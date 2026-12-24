package com.bory.scm.supplier.risk.domain;

import java.io.Serializable;
import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * SCM 风险评分指标（表 scm_supplier_risk_rule_item）。
 */
@TableName("scm_supplier_risk_rule_item")
public class ScmSupplierRiskRuleItem implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long ruleId;
    private String dimensionCode;
    private String metricCode;
    private String metricName;
    private BigDecimal weight;
    private String scoringMethod;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String thresholdConfig;
    private String dataSource;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceMetricCode;
    private String missingStrategy;
    private Integer isEnabled;
    private Integer sortOrder;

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
    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }
    public String getScoringMethod() { return scoringMethod; }
    public void setScoringMethod(String scoringMethod) { this.scoringMethod = scoringMethod; }
    public String getThresholdConfig() { return thresholdConfig; }
    public void setThresholdConfig(String thresholdConfig) { this.thresholdConfig = thresholdConfig; }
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
}
