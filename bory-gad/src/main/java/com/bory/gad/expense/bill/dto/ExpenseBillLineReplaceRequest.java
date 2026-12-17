package com.bory.gad.expense.bill.dto;

import java.util.List;

/** 行政费用明细整体替换请求。 */
public class ExpenseBillLineReplaceRequest {

    private Long companyId;
    private Long expenseId;
    private List<ExpenseBillLineRequest> items;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public List<ExpenseBillLineRequest> getItems() { return items; }
    public void setItems(List<ExpenseBillLineRequest> items) { this.items = items; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
