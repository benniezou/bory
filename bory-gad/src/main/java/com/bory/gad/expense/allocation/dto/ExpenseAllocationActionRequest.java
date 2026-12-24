package com.bory.gad.expense.allocation.dto;

/** 费用分摊单确认/取消/重算动作请求。 */
public class ExpenseAllocationActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
