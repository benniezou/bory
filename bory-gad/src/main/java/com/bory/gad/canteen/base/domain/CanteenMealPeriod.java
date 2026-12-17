package com.bory.gad.canteen.base.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * GAD 餐厅餐次定义（gad_canteen_meal_period）。
 */
@TableName("gad_canteen_meal_period")
public class CanteenMealPeriod implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("canteen_id")
    private Long canteenId;

    @TableField("meal_code")
    private String mealCode;

    @TableField("meal_name")
    private String mealName;

    @TableField("meal_type")
    private String mealType;

    @TableField("service_start_time")
    private LocalTime serviceStartTime;

    @TableField("service_end_time")
    private LocalTime serviceEndTime;

    @TableField("booking_required")
    private Integer bookingRequired;

    @TableField("booking_cutoff_minutes")
    private Integer bookingCutoffMinutes;

    @TableField("default_price")
    private BigDecimal defaultPrice;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("status")
    private String status;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public String getMealCode() { return mealCode; }
    public void setMealCode(String mealCode) { this.mealCode = mealCode; }
    public String getMealName() { return mealName; }
    public void setMealName(String mealName) { this.mealName = mealName; }
    public String getMealType() { return mealType; }
    public void setMealType(String mealType) { this.mealType = mealType; }
    public LocalTime getServiceStartTime() { return serviceStartTime; }
    public void setServiceStartTime(LocalTime serviceStartTime) { this.serviceStartTime = serviceStartTime; }
    public LocalTime getServiceEndTime() { return serviceEndTime; }
    public void setServiceEndTime(LocalTime serviceEndTime) { this.serviceEndTime = serviceEndTime; }
    public Integer getBookingRequired() { return bookingRequired; }
    public void setBookingRequired(Integer bookingRequired) { this.bookingRequired = bookingRequired; }
    public Integer getBookingCutoffMinutes() { return bookingCutoffMinutes; }
    public void setBookingCutoffMinutes(Integer bookingCutoffMinutes) { this.bookingCutoffMinutes = bookingCutoffMinutes; }
    public BigDecimal getDefaultPrice() { return defaultPrice; }
    public void setDefaultPrice(BigDecimal defaultPrice) { this.defaultPrice = defaultPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
