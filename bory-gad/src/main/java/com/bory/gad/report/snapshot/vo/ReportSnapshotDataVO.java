package com.bory.gad.report.snapshot.vo;

/** 统计快照明细视图。 */
public class ReportSnapshotDataVO {

    private String id;
    private String snapshotBatchId;
    private String companyId;
    private String dimensionKey;
    private String dimensionSnapshot;
    private String metricSnapshot;
    private String currencyCode;
    private String originalAmount;
    private String baseCurrencyCode;
    private String baseAmount;
    private String exchangeRate;
    private String createdAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSnapshotBatchId() {
        return snapshotBatchId;
    }

    public void setSnapshotBatchId(String snapshotBatchId) {
        this.snapshotBatchId = snapshotBatchId;
    }

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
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

    public String getOriginalAmount() {
        return originalAmount;
    }

    public void setOriginalAmount(String originalAmount) {
        this.originalAmount = originalAmount;
    }

    public String getBaseCurrencyCode() {
        return baseCurrencyCode;
    }

    public void setBaseCurrencyCode(String baseCurrencyCode) {
        this.baseCurrencyCode = baseCurrencyCode;
    }

    public String getBaseAmount() {
        return baseAmount;
    }

    public void setBaseAmount(String baseAmount) {
        this.baseAmount = baseAmount;
    }

    public String getExchangeRate() {
        return exchangeRate;
    }

    public void setExchangeRate(String exchangeRate) {
        this.exchangeRate = exchangeRate;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
