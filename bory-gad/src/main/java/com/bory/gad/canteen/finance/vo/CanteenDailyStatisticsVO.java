package com.bory.gad.canteen.finance.vo;

/** 餐厅营业日统计快照视图（ID/数量/金额/时间统一按字符串输出，避免 JS 精度损失）。 */
public class CanteenDailyStatisticsVO {

    private String id;
    private String companyId;
    private String canteenId;
    private String statisticsDate;
    private String mealPeriodId;
    private Integer eligibleCount;
    private Integer actualDinerCount;
    private String mealQuantity;
    private String grossAmount;
    private String subsidyAmount;
    private String payableAmount;
    private String currencyCode;
    private String generatedAt;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCanteenId() { return canteenId; }
    public void setCanteenId(String canteenId) { this.canteenId = canteenId; }
    public String getStatisticsDate() { return statisticsDate; }
    public void setStatisticsDate(String statisticsDate) { this.statisticsDate = statisticsDate; }
    public String getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(String mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public Integer getEligibleCount() { return eligibleCount; }
    public void setEligibleCount(Integer eligibleCount) { this.eligibleCount = eligibleCount; }
    public Integer getActualDinerCount() { return actualDinerCount; }
    public void setActualDinerCount(Integer actualDinerCount) { this.actualDinerCount = actualDinerCount; }
    public String getMealQuantity() { return mealQuantity; }
    public void setMealQuantity(String mealQuantity) { this.mealQuantity = mealQuantity; }
    public String getGrossAmount() { return grossAmount; }
    public void setGrossAmount(String grossAmount) { this.grossAmount = grossAmount; }
    public String getSubsidyAmount() { return subsidyAmount; }
    public void setSubsidyAmount(String subsidyAmount) { this.subsidyAmount = subsidyAmount; }
    public String getPayableAmount() { return payableAmount; }
    public void setPayableAmount(String payableAmount) { this.payableAmount = payableAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(String generatedAt) { this.generatedAt = generatedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
