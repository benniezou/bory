package com.bory.gad.canteen.meal.dto;

/** 就餐消费冲销分页查询条件。 */
public class CanteenMealReversalQuery {

    private Long companyId;

    private Long mealRecordId;

    private String reversalStatus;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMealRecordId() { return mealRecordId; }
    public void setMealRecordId(Long mealRecordId) { this.mealRecordId = mealRecordId; }
    public String getReversalStatus() { return reversalStatus; }
    public void setReversalStatus(String reversalStatus) { this.reversalStatus = reversalStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
