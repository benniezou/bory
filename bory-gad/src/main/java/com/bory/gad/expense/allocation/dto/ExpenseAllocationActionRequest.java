package com.bory.gad.expense.allocation.dto;

/** 费用分摊单确认/取消/重算动作请求。 */
public class ExpenseAllocationActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
