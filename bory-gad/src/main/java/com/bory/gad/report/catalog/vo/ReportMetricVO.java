package com.bory.gad.report.catalog.vo;

/** 报表指标定义视图。 */
public class ReportMetricVO {

    private String id;
    private String companyId;
    private String scopeType;
    private String metricCode;
    private String metricName;
    private String metricDomain;
    private String metricType;
    private String datasetId;
    private String expressionConfig;
    private String unitName;
    private Integer precisionScale;
    private String currencyMode;
    private String metricDescription;
    private Integer metricVersion;
    private String metricStatus;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getMetricCode() { return metricCode; }
    public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
    public String getMetricName() { return metricName; }
    public void setMetricName(String metricName) { this.metricName = metricName; }
    public String getMetricDomain() { return metricDomain; }
    public void setMetricDomain(String metricDomain) { this.metricDomain = metricDomain; }
    public String getMetricType() { return metricType; }
    public void setMetricType(String metricType) { this.metricType = metricType; }
    public String getDatasetId() { return datasetId; }
    public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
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
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
