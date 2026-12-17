package com.bory.gad.canteen.finance.dto;

/** 餐厅费用发起归集请求：仅费用 CONFIRMED 且归集状态 PENDING/FAILED 可发起/重试。 */
public class CanteenExpenseSyncCollectRequest {

    private Long companyId;
    private Long expenseId;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
}
