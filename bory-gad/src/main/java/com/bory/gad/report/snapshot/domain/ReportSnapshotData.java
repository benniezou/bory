package com.bory.gad.report.snapshot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** GAD-11 批次9C 行政报表统计快照明细（gad_report_snapshot_data）。 */
@TableName("gad_report_snapshot_data")
public class ReportSnapshotData implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("snapshot_batch_id")
    private Long snapshotBatchId;

    /** 统计公司ID */
    @TableField("company_id")
    private Long companyId;

    @TableField("dimension_key")
    private String dimensionKey;

    @TableField("dimension_snapshot")
    private String dimensionSnapshot;

    @TableField("metric_snapshot")
    private String metricSnapshot;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("original_amount")
    private BigDecimal originalAmount;

    @TableField("base_currency_code")
    private String baseCurrencyCode;

    @TableField("base_amount")
    private BigDecimal baseAmount;

    /** 财务汇率 */
    @TableField("exchange_rate")
    private BigDecimal exchangeRate;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSnapshotBatchId() {
        return snapshotBatchId;
    }

    public void setSnapshotBatchId(Long snapshotBatchId) {
        this.snapshotBatchId = snapshotBatchId;
    }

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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
