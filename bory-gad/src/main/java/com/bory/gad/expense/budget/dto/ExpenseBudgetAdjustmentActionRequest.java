package com.bory.gad.expense.budget.dto;

/** 预算调整单确认/取消请求。 */
public class ExpenseBudgetAdjustmentActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
