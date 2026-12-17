package com.bory.gad.expense.budget.dto;

/** 预算调整单分页查询条件。 */
public class ExpenseBudgetAdjustmentQuery {

    private Long companyId;
    private String keyword;
    private Long budgetId;
    private String adjustmentType;
    private String adjustmentStatus;
    private Long sourceBudgetId;
    private Long targetBudgetId;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getBudgetId() { return budgetId; }
    public void setBudgetId(Long budgetId) { this.budgetId = budgetId; }
    public String getAdjustmentType() { return adjustmentType; }
    public void setAdjustmentType(String adjustmentType) { this.adjustmentType = adjustmentType; }
    public String getAdjustmentStatus() { return adjustmentStatus; }
    public void setAdjustmentStatus(String adjustmentStatus) { this.adjustmentStatus = adjustmentStatus; }
    public Long getSourceBudgetId() { return sourceBudgetId; }
    public void setSourceBudgetId(Long sourceBudgetId) { this.sourceBudgetId = sourceBudgetId; }
    public Long getTargetBudgetId() { return targetBudgetId; }
    public void setTargetBudgetId(Long targetBudgetId) { this.targetBudgetId = targetBudgetId; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
