package com.bory.gad.expense.finance.vo;

/** 财务对账记录出参。 */
public class ExpenseReconciliationVO {

    private String id;
    private String companyId;
    private String reconciliationNo;
    private String reconciliationType;
    private String batchId;
    private String accountingPeriod;
    private String internalAmount;
    private String externalAmount;
    private String differenceAmount;
    private String currencyCode;
    private String reconciliationResult;
    private String reconciliationStatus;
    private String differenceReason;
    private String handledBy;
    private String handledAt;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getReconciliationNo() { return reconciliationNo; }
    public void setReconciliationNo(String reconciliationNo) { this.reconciliationNo = reconciliationNo; }
    public String getReconciliationType() { return reconciliationType; }
    public void setReconciliationType(String reconciliationType) { this.reconciliationType = reconciliationType; }
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }
    public String getAccountingPeriod() { return accountingPeriod; }
    public void setAccountingPeriod(String accountingPeriod) { this.accountingPeriod = accountingPeriod; }
    public String getInternalAmount() { return internalAmount; }
    public void setInternalAmount(String internalAmount) { this.internalAmount = internalAmount; }
    public String getExternalAmount() { return externalAmount; }
    public void setExternalAmount(String externalAmount) { this.externalAmount = externalAmount; }
    public String getDifferenceAmount() { return differenceAmount; }
    public void setDifferenceAmount(String differenceAmount) { this.differenceAmount = differenceAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReconciliationResult() { return reconciliationResult; }
    public void setReconciliationResult(String reconciliationResult) { this.reconciliationResult = reconciliationResult; }
    public String getReconciliationStatus() { return reconciliationStatus; }
    public void setReconciliationStatus(String reconciliationStatus) { this.reconciliationStatus = reconciliationStatus; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
    public String getHandledBy() { return handledBy; }
    public void setHandledBy(String handledBy) { this.handledBy = handledBy; }
    public String getHandledAt() { return handledAt; }
    public void setHandledAt(String handledAt) { this.handledAt = handledAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
