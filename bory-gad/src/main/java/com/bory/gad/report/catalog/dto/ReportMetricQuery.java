package com.bory.gad.report.catalog.dto;

/** 报表指标分页查询条件。companyId 为查询上下文公司，结果包含集团级（company_id 为空）指标。 */
public class ReportMetricQuery {

    private Long companyId;

    /** GROUP/COMPANY */
    private String scopeType;

    private String metricDomain;

    private String metricType;

    private Long datasetId;

    private String currencyMode;

    private String metricStatus;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getMetricDomain() { return metricDomain; }
    public void setMetricDomain(String metricDomain) { this.metricDomain = metricDomain; }
    public String getMetricType() { return metricType; }
    public void setMetricType(String metricType) { this.metricType = metricType; }
    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }
    public String getCurrencyMode() { return currencyMode; }
    public void setCurrencyMode(String currencyMode) { this.currencyMode = currencyMode; }
    public String getMetricStatus() { return metricStatus; }
    public void setMetricStatus(String metricStatus) { this.metricStatus = metricStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
