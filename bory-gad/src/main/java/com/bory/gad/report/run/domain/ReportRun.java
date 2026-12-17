package com.bory.gad.report.run.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** GAD报表运行记录（gad_report_run）。 */
@TableName("gad_report_run")
public class ReportRun {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("run_no")
    private String runNo;

    @TableField("report_id")
    private Long reportId;

    @TableField("report_version")
    private Integer reportVersion;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("execution_type")
    private String executionType;

    @TableField("query_parameters")
    private String queryParameters;

    @TableField("data_scope_snapshot")
    private String dataScopeSnapshot;

    @TableField("currency_view")
    private String currencyView;

    @TableField("base_currency_code")
    private String baseCurrencyCode;

    @TableField("exchange_rate_date")
    private LocalDate exchangeRateDate;

    @TableField("execution_status")
    private String executionStatus;

    @TableField("result_count")
    private Long resultCount;

    @TableField("execution_duration_ms")
    private Long executionDurationMs;

    @TableField("error_message")
    private String errorMessage;

    @TableField("executed_by")
    private Long executedBy;

    @TableField("started_at")
    private LocalDateTime startedAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public String getExecutionStatus() { return executionStatus; }
    public void setExecutionStatus(String executionStatus) { this.executionStatus = executionStatus; }
    public Long getResultCount() { return resultCount; }
    public void setResultCount(Long resultCount) { this.resultCount = resultCount; }
    public Long getExecutionDurationMs() { return executionDurationMs; }
    public void setExecutionDurationMs(Long executionDurationMs) { this.executionDurationMs = executionDurationMs; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Long getExecutedBy() { return executedBy; }
    public void setExecutedBy(Long executedBy) { this.executedBy = executedBy; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
