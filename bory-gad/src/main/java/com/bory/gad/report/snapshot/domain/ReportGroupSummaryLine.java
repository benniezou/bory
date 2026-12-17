package com.bory.gad.report.snapshot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** GAD-11 批次9C 行政报表集团汇总明细（gad_report_group_summary_line）。 */
@TableName("gad_report_group_summary_line")
public class ReportGroupSummaryLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("summary_batch_id")
    private Long summaryBatchId;

    @TableField("company_id")
    private Long companyId;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("metric_snapshot")
    private String metricSnapshot;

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

    public Long getSummaryBatchId() {
        return summaryBatchId;
    }

    public void setSummaryBatchId(Long summaryBatchId) {
        this.summaryBatchId = summaryBatchId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public String getMetricSnapshot() {
        return metricSnapshot;
    }

    public void setMetricSnapshot(String metricSnapshot) {
        this.metricSnapshot = metricSnapshot;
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
