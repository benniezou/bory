package com.bory.gad.expense.finance.dto;

import java.math.BigDecimal;

/** 财务交接批次明细新增请求。 */
public class ExpenseFinanceBatchLineRequest {

    private Long companyId;
    private Long batchId;
    private Long expenseId;
    private String expenseNoSnapshot;
    private BigDecimal lineAmount;
    private String currencyCode;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public String getExpenseNoSnapshot() { return expenseNoSnapshot; }
    public void setExpenseNoSnapshot(String expenseNoSnapshot) { this.expenseNoSnapshot = expenseNoSnapshot; }
    public BigDecimal getLineAmount() { return lineAmount; }
    public void setLineAmount(BigDecimal lineAmount) { this.lineAmount = lineAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
