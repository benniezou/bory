package com.bory.gad.canteen.base.dto;

import java.time.LocalDate;

/** 供餐计划分页查询条件。 */
public class CanteenServicePlanQuery {

    private Long companyId;

    private Long canteenId;

    private Long mealPeriodId;

    private String serviceStatus;

    private LocalDate serviceDateFrom;

    private LocalDate serviceDateTo;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public String getServiceStatus() { return serviceStatus; }
    public void setServiceStatus(String serviceStatus) { this.serviceStatus = serviceStatus; }
    public LocalDate getServiceDateFrom() { return serviceDateFrom; }
    public void setServiceDateFrom(LocalDate serviceDateFrom) { this.serviceDateFrom = serviceDateFrom; }
    public LocalDate getServiceDateTo() { return serviceDateTo; }
    public void setServiceDateTo(LocalDate serviceDateTo) { this.serviceDateTo = serviceDateTo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
