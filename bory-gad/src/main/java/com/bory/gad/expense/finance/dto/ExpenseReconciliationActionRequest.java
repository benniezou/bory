package com.bory.gad.expense.finance.dto;

/** 财务对账动作请求（确认/关闭，可选补充差异原因）。 */
public class ExpenseReconciliationActionRequest {

    private Long companyId;
    private String differenceReason;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
