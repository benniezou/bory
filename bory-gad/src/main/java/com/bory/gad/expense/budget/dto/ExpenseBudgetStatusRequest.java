package com.bory.gad.expense.budget.dto;

/** 行政费用预算状态变更请求（DRAFT → ACTIVE/CLOSED；ACTIVE ↔ FROZEN；ACTIVE/FROZEN → CLOSED）。 */
public class ExpenseBudgetStatusRequest {

    private Long companyId;
    private String status;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
