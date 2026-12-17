package com.bory.gad.expense.bill.dto;

/** 行政费用调整冲销分页查询。 */
public class ExpenseAdjustmentQuery {

    private Long companyId;
    private String keyword;
    private Long originalExpenseId;
    private String adjustmentType;
    private String adjustmentStatus;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getOriginalExpenseId() { return originalExpenseId; }
    public void setOriginalExpenseId(Long originalExpenseId) { this.originalExpenseId = originalExpenseId; }
    public String getAdjustmentType() { return adjustmentType; }
    public void setAdjustmentType(String adjustmentType) { this.adjustmentType = adjustmentType; }
    public String getAdjustmentStatus() { return adjustmentStatus; }
    public void setAdjustmentStatus(String adjustmentStatus) { this.adjustmentStatus = adjustmentStatus; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
