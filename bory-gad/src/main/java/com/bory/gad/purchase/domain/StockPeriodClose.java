package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政库存月结记录（表 gad_stock_period_close）。
 *
 * <p>状态：OPEN → CHECKING → CLOSED，以及 REOPENED；按 (company_id, period_code, close_version) 唯一。
 */
@TableName("gad_stock_period_close")
public class StockPeriodClose implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_OPEN = "OPEN";

    public static final String STATUS_CHECKING = "CHECKING";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final String STATUS_REOPENED = "REOPENED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("period_code")
    private String periodCode;

    @TableField("close_version")
    private Integer closeVersion;

    /** OPEN/CHECKING/CLOSED/REOPENED */
    @TableField("status")
    private String status;

    @TableField("total_item_count")
    private Integer totalItemCount;

    @TableField("total_stock_qty")
    private BigDecimal totalStockQty;

    @TableField("total_stock_amount")
    private BigDecimal totalStockAmount;

    @TableField("transaction_cutoff")
    private LocalDateTime transactionCutoff;

    @TableField("closed_by")
    private Long closedBy;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    @TableField("reopened_by")
    private Long reopenedBy;

    @TableField("reopened_at")
    private LocalDateTime reopenedAt;

    @TableField("reopen_reason")
    private String reopenReason;

    @TableField("check_result")
    private String checkResult;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getPeriodCode() { return periodCode; }
    public void setPeriodCode(String periodCode) { this.periodCode = periodCode; }
    public Integer getCloseVersion() { return closeVersion; }
    public void setCloseVersion(Integer closeVersion) { this.closeVersion = closeVersion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getTotalItemCount() { return totalItemCount; }
    public void setTotalItemCount(Integer totalItemCount) { this.totalItemCount = totalItemCount; }
    public BigDecimal getTotalStockQty() { return totalStockQty; }
    public void setTotalStockQty(BigDecimal totalStockQty) { this.totalStockQty = totalStockQty; }
    public BigDecimal getTotalStockAmount() { return totalStockAmount; }
    public void setTotalStockAmount(BigDecimal totalStockAmount) { this.totalStockAmount = totalStockAmount; }
    public LocalDateTime getTransactionCutoff() { return transactionCutoff; }
    public void setTransactionCutoff(LocalDateTime transactionCutoff) { this.transactionCutoff = transactionCutoff; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public Long getReopenedBy() { return reopenedBy; }
    public void setReopenedBy(Long reopenedBy) { this.reopenedBy = reopenedBy; }
    public LocalDateTime getReopenedAt() { return reopenedAt; }
    public void setReopenedAt(LocalDateTime reopenedAt) { this.reopenedAt = reopenedAt; }
    public String getReopenReason() { return reopenReason; }
    public void setReopenReason(String reopenReason) { this.reopenReason = reopenReason; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
