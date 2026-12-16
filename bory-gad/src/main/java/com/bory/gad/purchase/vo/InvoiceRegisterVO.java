package com.bory.gad.purchase.vo;

import java.util.List;

/** 发票登记出参。 */
public class InvoiceRegisterVO {

    private String id;

    private String companyId;

    private String supplierId;

    private String supplierName;

    private String invoiceNo;

    private String invoiceCode;

    private String invoiceDate;

    private String invoiceType;

    private String amount;

    private String taxAmount;

    private String taxRate;

    private String currencyCode;

    /** 关联执行单（服务端把 JSON 数组解成字符串列表）。 */
    private List<String> executionIds;

    private List<String> requestIds;

    private List<String> attachmentRefs;

    /** 1 疑似重复（同票号不同开票日）。 */
    private Integer isDuplicate;

    private String duplicateOfId;

    private String duplicateOfInvoiceNo;

    /** MANUAL / FMS_SYNC。 */
    private String registerChannel;

    private String syncBatchNo;

    private String remark;

    private String createdBy;

    private String createdByName;

    private String createdAt;

    private String updatedBy;

    private String updatedByName;

    private String updatedAt;

    private Integer version;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getInvoiceNo() { return invoiceNo; }
    public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public String getInvoiceCode() { return invoiceCode; }
    public void setInvoiceCode(String invoiceCode) { this.invoiceCode = invoiceCode; }
    public String getInvoiceDate() { return invoiceDate; }
    public void setInvoiceDate(String invoiceDate) { this.invoiceDate = invoiceDate; }
    public String getInvoiceType() { return invoiceType; }
    public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getTaxAmount() { return taxAmount; }
    public void setTaxAmount(String taxAmount) { this.taxAmount = taxAmount; }
    public String getTaxRate() { return taxRate; }
    public void setTaxRate(String taxRate) { this.taxRate = taxRate; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public List<String> getExecutionIds() { return executionIds; }
    public void setExecutionIds(List<String> executionIds) { this.executionIds = executionIds; }
    public List<String> getRequestIds() { return requestIds; }
    public void setRequestIds(List<String> requestIds) { this.requestIds = requestIds; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public Integer getIsDuplicate() { return isDuplicate; }
    public void setIsDuplicate(Integer isDuplicate) { this.isDuplicate = isDuplicate; }
    public String getDuplicateOfId() { return duplicateOfId; }
    public void setDuplicateOfId(String duplicateOfId) { this.duplicateOfId = duplicateOfId; }
    public String getDuplicateOfInvoiceNo() { return duplicateOfInvoiceNo; }
    public void setDuplicateOfInvoiceNo(String duplicateOfInvoiceNo) { this.duplicateOfInvoiceNo = duplicateOfInvoiceNo; }
    public String getRegisterChannel() { return registerChannel; }
    public void setRegisterChannel(String registerChannel) { this.registerChannel = registerChannel; }
    public String getSyncBatchNo() { return syncBatchNo; }
    public void setSyncBatchNo(String syncBatchNo) { this.syncBatchNo = syncBatchNo; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
