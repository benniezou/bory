package com.bory.gad.canteen.meal.dto;

import java.time.LocalDateTime;

/** 员工就餐记录分页查询条件。 */
public class CanteenMealRecordQuery {

    private Long companyId;

    private Long canteenId;

    private Long mealPeriodId;

    private Long employeeId;

    private String dinerType;

    private String recordSource;

    private String recordStatus;

    private String externalRecordNo;

    private LocalDateTime mealAtFrom;

    private LocalDateTime mealAtTo;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getDinerType() { return dinerType; }
    public void setDinerType(String dinerType) { this.dinerType = dinerType; }
    public String getRecordSource() { return recordSource; }
    public void setRecordSource(String recordSource) { this.recordSource = recordSource; }
    public String getRecordStatus() { return recordStatus; }
    public void setRecordStatus(String recordStatus) { this.recordStatus = recordStatus; }
    public String getExternalRecordNo() { return externalRecordNo; }
    public void setExternalRecordNo(String externalRecordNo) { this.externalRecordNo = externalRecordNo; }
    public LocalDateTime getMealAtFrom() { return mealAtFrom; }
    public void setMealAtFrom(LocalDateTime mealAtFrom) { this.mealAtFrom = mealAtFrom; }
    public LocalDateTime getMealAtTo() { return mealAtTo; }
    public void setMealAtTo(LocalDateTime mealAtTo) { this.mealAtTo = mealAtTo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
