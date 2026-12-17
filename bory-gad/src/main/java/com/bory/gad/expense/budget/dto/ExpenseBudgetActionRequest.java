package com.bory.gad.expense.budget.dto;

/** 行政费用预算重算请求（重算 available_amount = budget_amount + adjusted_amount - consumed_amount）。 */
public class ExpenseBudgetActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
