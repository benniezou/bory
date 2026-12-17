package com.bory.gad.expense.allocation.dto;

import java.util.List;

/** 费用分摊明细整体替换请求（仅 DRAFT 分摊单）。 */
public class ExpenseAllocationLineReplaceRequest {

    private Long companyId;
    private Long allocationId;
    private List<ExpenseAllocationLineRequest> items;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public List<ExpenseAllocationLineRequest> getItems() { return items; }
    public void setItems(List<ExpenseAllocationLineRequest> items) { this.items = items; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
