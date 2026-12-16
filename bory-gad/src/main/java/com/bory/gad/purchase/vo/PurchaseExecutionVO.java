package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 采购执行单出参。
 *
 * <p>金额链：amount（含税执行金额）与 taxAmount 分开返回；税额缺失时为 null（不写 0）。
 * 冲销单是独立的负数执行单（reversalOfId 指向原单），原单状态不覆盖。
 */
public class PurchaseExecutionVO {

    private String id;

    private String companyId;

    private String executionNo;

    private String taskId;

    private String taskNoSnapshot;

    private String requestId;

    private String executionType;

    private String authorizationBasis;

    private String supplierId;

    private String supplierNameSnapshot;

    private String executorId;

    private String executorName;

    private String purchaseDate;

    private String amount;

    private String taxAmount;

    private String currencyCode;

    private String status;

    private String poSyncStatus;

    private String poRefNo;

    private String confirmedBy;

    private String confirmedAt;

    private String rejectReason;

    private String reversalOfId;

    private String reverseReason;

    private String splitCheckNote;

    private List<String> attachmentRefs;

    private String remark;

    private Integer version;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private List<PurchaseExecutionItemVO> items;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getExecutionNo() { return executionNo; }
    public void setExecutionNo(String executionNo) { this.executionNo = executionNo; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getTaskNoSnapshot() { return taskNoSnapshot; }
    public void setTaskNoSnapshot(String taskNoSnapshot) { this.taskNoSnapshot = taskNoSnapshot; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getExecutionType() { return executionType; }
    public void setExecutionType(String executionType) { this.executionType = executionType; }
    public String getAuthorizationBasis() { return authorizationBasis; }
    public void setAuthorizationBasis(String authorizationBasis) { this.authorizationBasis = authorizationBasis; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getSupplierNameSnapshot() { return supplierNameSnapshot; }
    public void setSupplierNameSnapshot(String supplierNameSnapshot) { this.supplierNameSnapshot = supplierNameSnapshot; }
    public String getExecutorId() { return executorId; }
    public void setExecutorId(String executorId) { this.executorId = executorId; }
    public String getExecutorName() { return executorName; }
    public void setExecutorName(String executorName) { this.executorName = executorName; }
    public String getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(String purchaseDate) { this.purchaseDate = purchaseDate; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getTaxAmount() { return taxAmount; }
    public void setTaxAmount(String taxAmount) { this.taxAmount = taxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPoSyncStatus() { return poSyncStatus; }
    public void setPoSyncStatus(String poSyncStatus) { this.poSyncStatus = poSyncStatus; }
    public String getPoRefNo() { return poRefNo; }
    public void setPoRefNo(String poRefNo) { this.poRefNo = poRefNo; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public String getReversalOfId() { return reversalOfId; }
    public void setReversalOfId(String reversalOfId) { this.reversalOfId = reversalOfId; }
    public String getReverseReason() { return reverseReason; }
    public void setReverseReason(String reverseReason) { this.reverseReason = reverseReason; }
    public String getSplitCheckNote() { return splitCheckNote; }
    public void setSplitCheckNote(String splitCheckNote) { this.splitCheckNote = splitCheckNote; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<PurchaseExecutionItemVO> getItems() { return items; }
    public void setItems(List<PurchaseExecutionItemVO> items) { this.items = items; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
