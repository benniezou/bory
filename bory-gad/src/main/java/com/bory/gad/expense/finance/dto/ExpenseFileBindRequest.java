package com.bory.gad.expense.finance.dto;

/** 行政费用附件绑定请求。 */
public class ExpenseFileBindRequest {

    private Long companyId;
    private Long expenseId;
    private Long fileRelationId;
    private String fileCategory;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getFileCategory() { return fileCategory; }
    public void setFileCategory(String fileCategory) { this.fileCategory = fileCategory; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
