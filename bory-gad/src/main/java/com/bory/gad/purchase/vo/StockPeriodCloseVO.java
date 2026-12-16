package com.bory.gad.purchase.vo;

import java.util.List;

/** 库存月结记录视图。 */
public class StockPeriodCloseVO {

    private String id;

    private String companyId;

    private String periodCode;

    private Integer closeVersion;

    private String status;

    private Integer totalItemCount;

    private String totalStockQty;

    private String totalStockAmount;

    private String transactionCutoff;

    private String closedBy;

    private String closedAt;

    private String reopenedBy;

    private String reopenedAt;

    private String reopenReason;

    private String checkResult;

    private String remark;

    private String createdAt;

    private List<StockPeriodSnapshotVO> snapshots;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getPeriodCode() { return periodCode; }
    public void setPeriodCode(String periodCode) { this.periodCode = periodCode; }
    public Integer getCloseVersion() { return closeVersion; }
    public void setCloseVersion(Integer closeVersion) { this.closeVersion = closeVersion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getTotalItemCount() { return totalItemCount; }
    public void setTotalItemCount(Integer totalItemCount) { this.totalItemCount = totalItemCount; }
    public String getTotalStockQty() { return totalStockQty; }
    public void setTotalStockQty(String totalStockQty) { this.totalStockQty = totalStockQty; }
    public String getTotalStockAmount() { return totalStockAmount; }
    public void setTotalStockAmount(String totalStockAmount) { this.totalStockAmount = totalStockAmount; }
    public String getTransactionCutoff() { return transactionCutoff; }
    public void setTransactionCutoff(String transactionCutoff) { this.transactionCutoff = transactionCutoff; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
    public String getClosedAt() { return closedAt; }
    public void setClosedAt(String closedAt) { this.closedAt = closedAt; }
    public String getReopenedBy() { return reopenedBy; }
    public void setReopenedBy(String reopenedBy) { this.reopenedBy = reopenedBy; }
    public String getReopenedAt() { return reopenedAt; }
    public void setReopenedAt(String reopenedAt) { this.reopenedAt = reopenedAt; }
    public String getReopenReason() { return reopenReason; }
    public void setReopenReason(String reopenReason) { this.reopenReason = reopenReason; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<StockPeriodSnapshotVO> getSnapshots() { return snapshots; }
    public void setSnapshots(List<StockPeriodSnapshotVO> snapshots) { this.snapshots = snapshots; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
