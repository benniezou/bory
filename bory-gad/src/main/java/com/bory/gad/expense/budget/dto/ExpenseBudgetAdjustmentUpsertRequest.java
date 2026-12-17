package com.bory.gad.expense.budget.dto;

import java.math.BigDecimal;

/** 预算调整单新增/修改请求（adjustmentNo 由系统按 GAD_EXPENSE_BUDGET_ADJUSTMENT 规则生成，不允许手工指定）。 */
public class ExpenseBudgetAdjustmentUpsertRequest {

    private Long companyId;
    private String adjustmentNo;
    private Long budgetId;
    private String adjustmentType;
    private BigDecimal adjustmentAmount;
    private String currencyCode;
    private Long sourceBudgetId;
    private Long targetBudgetId;
    private String adjustmentReason;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getAdjustmentNo() { return adjustmentNo; }
    public void setAdjustmentNo(String adjustmentNo) { this.adjustmentNo = adjustmentNo; }
    public Long getBudgetId() { return budgetId; }
    public void setBudgetId(Long budgetId) { this.budgetId = budgetId; }
    public String getAdjustmentType() { return adjustmentType; }
    public void setAdjustmentType(String adjustmentType) { this.adjustmentType = adjustmentType; }
    public BigDecimal getAdjustmentAmount() { return adjustmentAmount; }
    public void setAdjustmentAmount(BigDecimal adjustmentAmount) { this.adjustmentAmount = adjustmentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Long getSourceBudgetId() { return sourceBudgetId; }
    public void setSourceBudgetId(Long sourceBudgetId) { this.sourceBudgetId = sourceBudgetId; }
    public Long getTargetBudgetId() { return targetBudgetId; }
    public void setTargetBudgetId(Long targetBudgetId) { this.targetBudgetId = targetBudgetId; }
    public String getAdjustmentReason() { return adjustmentReason; }
    public void setAdjustmentReason(String adjustmentReason) { this.adjustmentReason = adjustmentReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
