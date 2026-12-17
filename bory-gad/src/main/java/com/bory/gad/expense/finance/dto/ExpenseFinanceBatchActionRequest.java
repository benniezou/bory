package com.bory.gad.expense.finance.dto;

/** 财务交接批次动作通用请求（校验/发送/取消）。 */
public class ExpenseFinanceBatchActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
