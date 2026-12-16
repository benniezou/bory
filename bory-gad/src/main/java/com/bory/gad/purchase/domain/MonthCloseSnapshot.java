package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 月度结账快照行（表 gad_month_close_snapshot，GAD-02.1.8 §12）。
 *
 * <p>快照的定义是「当时算出来的数」，必须固化：结账后不得改、不得删，
 * 重跑生成新批次的新快照，旧批次快照原样保留（G10/G11）。
 */
@TableName("gad_month_close_snapshot")
public class MonthCloseSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("close_id")
    private Long closeId;

    @TableField("period_key")
    private String periodKey;

    /** LEDGER_SUMMARY / DIMENSION / SUPPLIER / ITEM / CATEGORY */
    @TableField("snapshot_type")
    private String snapshotType;

    /** 维度组合 JSON（供应商/分类/物品/币种）。 */
    @TableField("dimension_json")
    private String dimensionJson;

    @TableField("procurement_amount")
    private BigDecimal procurementAmount;

    @TableField("acceptance_amount")
    private BigDecimal acceptanceAmount;

    @TableField("invoice_amount")
    private BigDecimal invoiceAmount;

    /** 付款金额，财务未回传时为 NULL。 */
    @TableField("payment_amount")
    private BigDecimal paymentAmount;

    @TableField("row_count")
    private Integer rowCount;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCloseId() { return closeId; }
    public void setCloseId(Long closeId) { this.closeId = closeId; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getSnapshotType() { return snapshotType; }
    public void setSnapshotType(String snapshotType) { this.snapshotType = snapshotType; }
    public String getDimensionJson() { return dimensionJson; }
    public void setDimensionJson(String dimensionJson) { this.dimensionJson = dimensionJson; }
    public BigDecimal getProcurementAmount() { return procurementAmount; }
    public void setProcurementAmount(BigDecimal procurementAmount) { this.procurementAmount = procurementAmount; }
    public BigDecimal getAcceptanceAmount() { return acceptanceAmount; }
    public void setAcceptanceAmount(BigDecimal acceptanceAmount) { this.acceptanceAmount = acceptanceAmount; }
    public BigDecimal getInvoiceAmount() { return invoiceAmount; }
    public void setInvoiceAmount(BigDecimal invoiceAmount) { this.invoiceAmount = invoiceAmount; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public Integer getRowCount() { return rowCount; }
    public void setRowCount(Integer rowCount) { this.rowCount = rowCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
