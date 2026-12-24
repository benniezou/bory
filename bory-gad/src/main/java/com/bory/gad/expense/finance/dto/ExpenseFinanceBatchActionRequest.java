package com.bory.gad.expense.finance.dto;

/** 财务交接批次动作通用请求（校验/发送/取消）。 */
public class ExpenseFinanceBatchActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
