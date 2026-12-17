package com.bory.gad.report.catalog.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** GAD行政报表指标定义（gad_report_metric）。 */
@TableName("gad_report_metric")
public class ReportMetric {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("metric_code")
    private String metricCode;

    @TableField("metric_name")
    private String metricName;

    @TableField("metric_domain")
    private String metricDomain;

    @TableField("metric_type")
    private String metricType;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("expression_config")
    private String expressionConfig;

    @TableField("unit_name")
    private String unitName;

    @TableField("precision_scale")
    private Integer precisionScale;

    @TableField("currency_mode")
    private String currencyMode;

    @TableField("metric_description")
    private String metricDescription;

    @TableField("metric_version")
    private Integer metricVersion;

    @TableField("metric_status")
    private String metricStatus;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMetricCode() { return metricCode; }
    public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
    public String getMetricName() { return metricName; }
    public void setMetricName(String metricName) { this.metricName = metricName; }
    public String getMetricDomain() { return metricDomain; }
    public void setMetricDomain(String metricDomain) { this.metricDomain = metricDomain; }
    public String getMetricType() { return metricType; }
    public void setMetricType(String metricType) { this.metricType = metricType; }
    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }
    public String getExpressionConfig() { return expressionConfig; }
    public void setExpressionConfig(String expressionConfig) { this.expressionConfig = expressionConfig; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public Integer getPrecisionScale() { return precisionScale; }
    public void setPrecisionScale(Integer precisionScale) { this.precisionScale = precisionScale; }
    public String getCurrencyMode() { return currencyMode; }
    public void setCurrencyMode(String currencyMode) { this.currencyMode = currencyMode; }
    public String getMetricDescription() { return metricDescription; }
    public void setMetricDescription(String metricDescription) { this.metricDescription = metricDescription; }
    public Integer getMetricVersion() { return metricVersion; }
    public void setMetricVersion(Integer metricVersion) { this.metricVersion = metricVersion; }
    public String getMetricStatus() { return metricStatus; }
    public void setMetricStatus(String metricStatus) { this.metricStatus = metricStatus; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
