package com.bory.gad.canteen.base.dto;

/** 员工就餐资格规则分页查询条件。 */
public class CanteenEligibilityRuleQuery {

    private Long companyId;

    private String status;

    private Long canteenId;

    private Long mealPeriodId;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
