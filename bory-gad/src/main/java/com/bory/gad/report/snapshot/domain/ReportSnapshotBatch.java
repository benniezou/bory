package com.bory.gad.report.snapshot.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** GAD-11 批次9C 行政报表统计快照批次（gad_report_snapshot_batch）。 */
@TableName("gad_report_snapshot_batch")
public class ReportSnapshotBatch implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 公司ID，NULL表示集团汇总 */
    @TableField("company_id")
    private Long companyId;

    @TableField("snapshot_no")
    private String snapshotNo;

    @TableField("snapshot_domain")
    private String snapshotDomain;

    @TableField("snapshot_type")
    private String snapshotType;

    @TableField("period_code")
    private String periodCode;

    @TableField("data_cutoff_at")
    private LocalDateTime dataCutoffAt;

    @TableField("currency_view")
    private String currencyView;

    @TableField("base_currency_code")
    private String baseCurrencyCode;

    @TableField("exchange_rate_date")
    private LocalDate exchangeRateDate;

    @TableField("snapshot_status")
    private String snapshotStatus;

    @TableField("record_count")
    private Long recordCount;

    @TableField("error_message")
    private String errorMessage;

    @TableField("generated_by")
    private Long generatedBy;

    @TableField("generated_at")
    private LocalDateTime generatedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getSnapshotNo() {
        return snapshotNo;
    }

    public void setSnapshotNo(String snapshotNo) {
        this.snapshotNo = snapshotNo;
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

    public String getSnapshotStatus() {
        return snapshotStatus;
    }

    public void setSnapshotStatus(String snapshotStatus) {
        this.snapshotStatus = snapshotStatus;
    }

    public Long getRecordCount() {
        return recordCount;
    }

    public void setRecordCount(Long recordCount) {
        this.recordCount = recordCount;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Long getGeneratedBy() {
        return generatedBy;
    }

    public void setGeneratedBy(Long generatedBy) {
        this.generatedBy = generatedBy;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
