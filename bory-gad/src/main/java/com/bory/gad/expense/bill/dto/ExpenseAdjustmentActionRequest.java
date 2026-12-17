package com.bory.gad.expense.bill.dto;

/** 行政费用调整单动作请求（确认/过账/取消）。 */
public class ExpenseAdjustmentActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
