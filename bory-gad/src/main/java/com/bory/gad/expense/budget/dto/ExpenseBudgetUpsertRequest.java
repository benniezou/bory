package com.bory.gad.expense.budget.dto;

import java.math.BigDecimal;

/** 行政费用预算新增/修改请求（budgetNo 由系统按 GAD_EXPENSE_BUDGET 规则生成，不允许手工指定）。 */
public class ExpenseBudgetUpsertRequest {

    private Long companyId;
    private String budgetNo;
    private String budgetName;
    private Long budgetPeriodId;
    private Long expenseCategoryId;
    private Long departmentId;
    private String costCenterCode;
    private String currencyCode;
    private BigDecimal budgetAmount;
    private String controlMode;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBudgetNo() { return budgetNo; }
    public void setBudgetNo(String budgetNo) { this.budgetNo = budgetNo; }
    public String getBudgetName() { return budgetName; }
    public void setBudgetName(String budgetName) { this.budgetName = budgetName; }
    public Long getBudgetPeriodId() { return budgetPeriodId; }
    public void setBudgetPeriodId(Long budgetPeriodId) { this.budgetPeriodId = budgetPeriodId; }
    public Long getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(Long expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getCostCenterCode() { return costCenterCode; }
    public void setCostCenterCode(String costCenterCode) { this.costCenterCode = costCenterCode; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(BigDecimal budgetAmount) { this.budgetAmount = budgetAmount; }
    public String getControlMode() { return controlMode; }
    public void setControlMode(String controlMode) { this.controlMode = controlMode; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
