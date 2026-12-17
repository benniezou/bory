package com.bory.gad.report.catalog.dto;

/** 报表指标新增/修改请求。expression_config 为受控表达式配置，禁止原始 SQL。 */
public class ReportMetricUpsertRequest {

    private Long id;

    /** GROUP/COMPANY；不传时按 companyId 是否为空推断。 */
    private String scopeType;

    private Long companyId;

    private String metricCode;

    private String metricName;

    private String metricDomain;

    /** COUNT/SUM/AVG/RATIO/RATE/DURATION */
    private String metricType;

    private Long datasetId;

    private String expressionConfig;

    private String unitName;

    private Integer precisionScale;

    /** NONE/ORIGINAL/BASE */
    private String currencyMode;

    private String metricDescription;

    /** 修改时如传入必须与当前版本一致。 */
    private Integer metricVersion;

    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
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
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
