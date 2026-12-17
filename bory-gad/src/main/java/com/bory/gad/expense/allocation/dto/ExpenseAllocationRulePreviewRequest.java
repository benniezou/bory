package com.bory.gad.expense.allocation.dto;

import java.math.BigDecimal;
import java.util.List;

/** 费用分摊规则试算预览请求（比例校验 + 尾差处理）。 */
public class ExpenseAllocationRulePreviewRequest {

    private Long companyId;
    private BigDecimal totalAmount;
    private List<ExpenseAllocationPreviewItem> items;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public List<ExpenseAllocationPreviewItem> getItems() { return items; }
    public void setItems(List<ExpenseAllocationPreviewItem> items) { this.items = items; }
}
