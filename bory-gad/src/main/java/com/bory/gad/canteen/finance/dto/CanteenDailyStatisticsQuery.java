package com.bory.gad.canteen.finance.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 餐厅营业日统计快照分页查询。 */
public class CanteenDailyStatisticsQuery {

    private Long companyId;
    private Long canteenId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate statisticsDate;
    private Long mealPeriodId;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public LocalDate getStatisticsDate() { return statisticsDate; }
    public void setStatisticsDate(LocalDate statisticsDate) { this.statisticsDate = statisticsDate; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
