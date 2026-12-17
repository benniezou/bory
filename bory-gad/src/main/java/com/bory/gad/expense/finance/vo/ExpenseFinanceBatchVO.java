package com.bory.gad.expense.finance.vo;

/** 财务交接批次出参。 */
public class ExpenseFinanceBatchVO {

    private String id;
    private String companyId;
    private String batchNo;
    private String batchDate;
    private String accountingPeriod;
    private String currencyCode;
    private Integer documentCount;
    private String totalNetAmount;
    private String totalTaxAmount;
    private String totalGrossAmount;
    private String batchStatus;
    private String externalBatchId;
    private String externalResult;
    private String sentAt;
    private String completedAt;
    private String errorMessage;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public String getBatchDate() { return batchDate; }
    public void setBatchDate(String batchDate) { this.batchDate = batchDate; }
    public String getAccountingPeriod() { return accountingPeriod; }
    public void setAccountingPeriod(String accountingPeriod) { this.accountingPeriod = accountingPeriod; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getDocumentCount() { return documentCount; }
    public void setDocumentCount(Integer documentCount) { this.documentCount = documentCount; }
    public String getTotalNetAmount() { return totalNetAmount; }
    public void setTotalNetAmount(String totalNetAmount) { this.totalNetAmount = totalNetAmount; }
    public String getTotalTaxAmount() { return totalTaxAmount; }
    public void setTotalTaxAmount(String totalTaxAmount) { this.totalTaxAmount = totalTaxAmount; }
    public String getTotalGrossAmount() { return totalGrossAmount; }
    public void setTotalGrossAmount(String totalGrossAmount) { this.totalGrossAmount = totalGrossAmount; }
    public String getBatchStatus() { return batchStatus; }
    public void setBatchStatus(String batchStatus) { this.batchStatus = batchStatus; }
    public String getExternalBatchId() { return externalBatchId; }
    public void setExternalBatchId(String externalBatchId) { this.externalBatchId = externalBatchId; }
    public String getExternalResult() { return externalResult; }
    public void setExternalResult(String externalResult) { this.externalResult = externalResult; }
    public String getSentAt() { return sentAt; }
    public void setSentAt(String sentAt) { this.sentAt = sentAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
