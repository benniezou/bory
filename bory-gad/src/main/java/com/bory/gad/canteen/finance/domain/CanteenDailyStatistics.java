package com.bory.gad.canteen.finance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD 餐厅营业日统计快照（gad_canteen_daily_statistics）。
 */
@TableName("gad_canteen_daily_statistics")
public class CanteenDailyStatistics implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("canteen_id")
    private Long canteenId;

    @TableField("statistics_date")
    private LocalDate statisticsDate;

    @TableField("meal_period_id")
    private Long mealPeriodId;

    @TableField("eligible_count")
    private Integer eligibleCount;

    @TableField("actual_diner_count")
    private Integer actualDinerCount;

    @TableField("meal_quantity")
    private BigDecimal mealQuantity;

    @TableField("gross_amount")
    private BigDecimal grossAmount;

    @TableField("subsidy_amount")
    private BigDecimal subsidyAmount;

    @TableField("payable_amount")
    private BigDecimal payableAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("generated_at")
    private LocalDateTime generatedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public LocalDate getStatisticsDate() { return statisticsDate; }
    public void setStatisticsDate(LocalDate statisticsDate) { this.statisticsDate = statisticsDate; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public Integer getEligibleCount() { return eligibleCount; }
    public void setEligibleCount(Integer eligibleCount) { this.eligibleCount = eligibleCount; }
    public Integer getActualDinerCount() { return actualDinerCount; }
    public void setActualDinerCount(Integer actualDinerCount) { this.actualDinerCount = actualDinerCount; }
    public BigDecimal getMealQuantity() { return mealQuantity; }
    public void setMealQuantity(BigDecimal mealQuantity) { this.mealQuantity = mealQuantity; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public BigDecimal getSubsidyAmount() { return subsidyAmount; }
    public void setSubsidyAmount(BigDecimal subsidyAmount) { this.subsidyAmount = subsidyAmount; }
    public BigDecimal getPayableAmount() { return payableAmount; }
    public void setPayableAmount(BigDecimal payableAmount) { this.payableAmount = payableAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime generatedAt) { this.generatedAt = generatedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
