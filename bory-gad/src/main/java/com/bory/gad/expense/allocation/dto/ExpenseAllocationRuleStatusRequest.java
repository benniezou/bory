package com.bory.gad.expense.allocation.dto;

/** 费用分摊规则状态变更请求。 */
public class ExpenseAllocationRuleStatusRequest {

    private String status;
    private String reason;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
