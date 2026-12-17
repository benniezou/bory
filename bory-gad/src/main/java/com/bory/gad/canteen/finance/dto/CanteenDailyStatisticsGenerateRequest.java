package com.bory.gad.canteen.finance.dto;

import java.time.LocalDate;

/**
 * 餐厅营业日统计快照生成请求（单条/批量共用）。
 * canteenId 单条必填、批量可选（空表示全部餐厅）；statisticsDate 缺省当天；mealPeriodId 空表示全天。
 */
public class CanteenDailyStatisticsGenerateRequest {

    private Long companyId;
    private Long canteenId;
    private LocalDate statisticsDate;
    private Long mealPeriodId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public LocalDate getStatisticsDate() { return statisticsDate; }
    public void setStatisticsDate(LocalDate statisticsDate) { this.statisticsDate = statisticsDate; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
