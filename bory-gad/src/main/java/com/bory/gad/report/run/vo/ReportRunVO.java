package com.bory.gad.report.run.vo;

/** 报表运行记录视图。 */
public class ReportRunVO {

    private String id;
    private String companyId;
    private String runNo;
    private String reportId;
    private Integer reportVersion;
    private String datasetId;
    private String executionType;
    private String queryParameters;
    private String dataScopeSnapshot;
    private String currencyView;
    private String baseCurrencyCode;
    private String exchangeRateDate;
    private String executionStatus;
    private Long resultCount;
    private Long executionDurationMs;
    private String errorMessage;
    private String executedBy;
    private String startedAt;
    private String completedAt;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getRunNo() { return runNo; }
    public void setRunNo(String runNo) { this.runNo = runNo; }
    public String getReportId() { return reportId; }
    public void setReportId(String reportId) { this.reportId = reportId; }
    public Integer getReportVersion() { return reportVersion; }
    public void setReportVersion(Integer reportVersion) { this.reportVersion = reportVersion; }
    public String getDatasetId() { return datasetId; }
    public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
    public String getExecutionType() { return executionType; }
    public void setExecutionType(String executionType) { this.executionType = executionType; }
    public String getQueryParameters() { return queryParameters; }
    public void setQueryParameters(String queryParameters) { this.queryParameters = queryParameters; }
    public String getDataScopeSnapshot() { return dataScopeSnapshot; }
    public void setDataScopeSnapshot(String dataScopeSnapshot) { this.dataScopeSnapshot = dataScopeSnapshot; }
    public String getCurrencyView() { return currencyView; }
    public void setCurrencyView(String currencyView) { this.currencyView = currencyView; }
    public String getBaseCurrencyCode() { return baseCurrencyCode; }
    public void setBaseCurrencyCode(String baseCurrencyCode) { this.baseCurrencyCode = baseCurrencyCode; }
    public String getExchangeRateDate() { return exchangeRateDate; }
    public void setExchangeRateDate(String exchangeRateDate) { this.exchangeRateDate = exchangeRateDate; }
    public String getExecutionStatus() { return executionStatus; }
    public void setExecutionStatus(String executionStatus) { this.executionStatus = executionStatus; }
    public Long getResultCount() { return resultCount; }
    public void setResultCount(Long resultCount) { this.resultCount = resultCount; }
    public Long getExecutionDurationMs() { return executionDurationMs; }
    public void setExecutionDurationMs(Long executionDurationMs) { this.executionDurationMs = executionDurationMs; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getExecutedBy() { return executedBy; }
    public void setExecutedBy(String executedBy) { this.executedBy = executedBy; }
    public String getStartedAt() { return startedAt; }
    public void setStartedAt(String startedAt) { this.startedAt = startedAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
