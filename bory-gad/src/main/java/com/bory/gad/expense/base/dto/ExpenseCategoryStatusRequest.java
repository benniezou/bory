package com.bory.gad.expense.base.dto;

/** 行政费用分类状态变更请求。 */
public class ExpenseCategoryStatusRequest {

    private String status;
    private String reason;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
