package com.bory.gad.report.snapshot.dto;

import java.math.BigDecimal;

/** 统计快照明细追加单行请求。 */
public class ReportSnapshotDataItemRequest {

    private Long companyId;
    private String dimensionKey;
    private String dimensionSnapshot;
    private String metricSnapshot;
    private String currencyCode;
    private BigDecimal originalAmount;
    private String baseCurrencyCode;
    private BigDecimal baseAmount;
    private BigDecimal exchangeRate;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getDimensionKey() {
        return dimensionKey;
    }

    public void setDimensionKey(String dimensionKey) {
        this.dimensionKey = dimensionKey;
    }

    public String getDimensionSnapshot() {
        return dimensionSnapshot;
    }

    public void setDimensionSnapshot(String dimensionSnapshot) {
        this.dimensionSnapshot = dimensionSnapshot;
    }

    public String getMetricSnapshot() {
        return metricSnapshot;
    }

    public void setMetricSnapshot(String metricSnapshot) {
        this.metricSnapshot = metricSnapshot;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public BigDecimal getOriginalAmount() {
        return originalAmount;
    }

    public void setOriginalAmount(BigDecimal originalAmount) {
        this.originalAmount = originalAmount;
    }

    public String getBaseCurrencyCode() {
        return baseCurrencyCode;
    }

    public void setBaseCurrencyCode(String baseCurrencyCode) {
        this.baseCurrencyCode = baseCurrencyCode;
    }

    public BigDecimal getBaseAmount() {
        return baseAmount;
    }

    public void setBaseAmount(BigDecimal baseAmount) {
        this.baseAmount = baseAmount;
    }

    public BigDecimal getExchangeRate() {
        return exchangeRate;
    }

    public void setExchangeRate(BigDecimal exchangeRate) {
        this.exchangeRate = exchangeRate;
    }
}
