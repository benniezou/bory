package com.bory.gad.expense.finance.dto;

import java.math.BigDecimal;

/** 财务对账记录新增请求（reconciliationNo 由系统发号，请求携带时将被拒绝）。 */
public class ExpenseReconciliationRequest {

    private Long companyId;
    private String reconciliationNo;
    private String reconciliationType;
    private Long batchId;
    private String accountingPeriod;
    private BigDecimal internalAmount;
    private BigDecimal externalAmount;
    private String currencyCode;
    private String reconciliationResult;
    private String differenceReason;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReconciliationNo() { return reconciliationNo; }
    public void setReconciliationNo(String reconciliationNo) { this.reconciliationNo = reconciliationNo; }
    public String getReconciliationType() { return reconciliationType; }
    public void setReconciliationType(String reconciliationType) { this.reconciliationType = reconciliationType; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public String getAccountingPeriod() { return accountingPeriod; }
    public void setAccountingPeriod(String accountingPeriod) { this.accountingPeriod = accountingPeriod; }
    public BigDecimal getInternalAmount() { return internalAmount; }
    public void setInternalAmount(BigDecimal internalAmount) { this.internalAmount = internalAmount; }
    public BigDecimal getExternalAmount() { return externalAmount; }
    public void setExternalAmount(BigDecimal externalAmount) { this.externalAmount = externalAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReconciliationResult() { return reconciliationResult; }
    public void setReconciliationResult(String reconciliationResult) { this.reconciliationResult = reconciliationResult; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
