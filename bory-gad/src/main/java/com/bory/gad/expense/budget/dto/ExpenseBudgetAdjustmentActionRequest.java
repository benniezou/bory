package com.bory.gad.expense.budget.dto;

/** 预算调整单确认/取消请求。 */
public class ExpenseBudgetAdjustmentActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
