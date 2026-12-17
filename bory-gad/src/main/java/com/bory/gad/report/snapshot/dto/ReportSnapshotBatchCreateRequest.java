package com.bory.gad.report.snapshot.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 统计快照批次创建请求（snapshotNo、状态、生成人/时间由服务端生成）。 */
public class ReportSnapshotBatchCreateRequest {

    private Long companyId;
    private String snapshotDomain;
    private String snapshotType;
    private String periodCode;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dataCutoffAt;
    private String currencyView;
    private String baseCurrencyCode;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate exchangeRateDate;
    private String reason;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getSnapshotDomain() {
        return snapshotDomain;
    }

    public void setSnapshotDomain(String snapshotDomain) {
        this.snapshotDomain = snapshotDomain;
    }

    public String getSnapshotType() {
        return snapshotType;
    }

    public void setSnapshotType(String snapshotType) {
        this.snapshotType = snapshotType;
    }

    public String getPeriodCode() {
        return periodCode;
    }

    public void setPeriodCode(String periodCode) {
        this.periodCode = periodCode;
    }

    public LocalDateTime getDataCutoffAt() {
        return dataCutoffAt;
    }

    public void setDataCutoffAt(LocalDateTime dataCutoffAt) {
        this.dataCutoffAt = dataCutoffAt;
    }

    public String getCurrencyView() {
        return currencyView;
    }

    public void setCurrencyView(String currencyView) {
        this.currencyView = currencyView;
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

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
