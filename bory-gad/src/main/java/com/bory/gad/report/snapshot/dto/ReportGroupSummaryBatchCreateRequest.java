package com.bory.gad.report.snapshot.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 集团报表汇总批次创建请求（summaryNo、状态由服务端生成）。 */
public class ReportGroupSummaryBatchCreateRequest {

    private Long reportId;
    private String periodCode;
    private String summaryMode;
    private String baseCurrencyCode;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate exchangeRateDate;
    private Integer companyCount;
    private Long generatedBy;
    private String reason;

    public Long getReportId() {
        return reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public String getPeriodCode() {
        return periodCode;
    }

    public void setPeriodCode(String periodCode) {
        this.periodCode = periodCode;
    }

    public String getSummaryMode() {
        return summaryMode;
    }

    public void setSummaryMode(String summaryMode) {
        this.summaryMode = summaryMode;
    }

    public String getBaseCurrencyCode() {
        return baseCurrencyCode;
    }

    public void setBaseCurrencyCode(String baseCurrencyCode) {
        this.baseCurrencyCode = baseCurrencyCode;
    }

    public LocalDate getExchangeRateDate() {
        return exchangeRateDate;
    }

    public void setExchangeRateDate(LocalDate exchangeRateDate) {
        this.exchangeRateDate = exchangeRateDate;
    }

    public Integer getCompanyCount() {
        return companyCount;
    }

    public void setCompanyCount(Integer companyCount) {
        this.companyCount = companyCount;
    }

    public Long getGeneratedBy() {
        return generatedBy;
    }

    public void setGeneratedBy(Long generatedBy) {
        this.generatedBy = generatedBy;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
