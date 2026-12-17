package com.bory.gad.report.run.dto;

import java.time.LocalDate;

/** 报表运行记录创建请求（run_no 由系统发号，拒绝手工填写）。 */
public class ReportRunCreateRequest {

    private Long companyId;
    /** 仅用于拒绝手工编号：非空即报错。 */
    private String runNo;
    private Long reportId;
    private Integer reportVersion;
    private Long datasetId;
    private String executionType;
    private String queryParameters;
    private String dataScopeSnapshot;
    private String currencyView;
    private String baseCurrencyCode;
    private LocalDate exchangeRateDate;
    private Long executedBy;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRunNo() { return runNo; }
    public void setRunNo(String runNo) { this.runNo = runNo; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public Integer getReportVersion() { return reportVersion; }
    public void setReportVersion(Integer reportVersion) { this.reportVersion = reportVersion; }
    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }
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
    public LocalDate getExchangeRateDate() { return exchangeRateDate; }
    public void setExchangeRateDate(LocalDate exchangeRateDate) { this.exchangeRateDate = exchangeRateDate; }
    public Long getExecutedBy() { return executedBy; }
    public void setExecutedBy(Long executedBy) { this.executedBy = executedBy; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
