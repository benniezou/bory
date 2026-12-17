package com.bory.gad.canteen.base.dto;

import java.math.BigDecimal;
import java.time.LocalTime;

/** 餐次定义新增/修改请求。 */
public class CanteenMealPeriodUpsertRequest {

    private Long id;

    private Long companyId;

    private Long canteenId;

    private String mealCode;

    private String mealName;

    private String mealType;

    private LocalTime serviceStartTime;

    private LocalTime serviceEndTime;

    /** 0/1，默认 0 */
    private Integer bookingRequired;

    private Integer bookingCutoffMinutes;

    private BigDecimal defaultPrice;

    private String currencyCode;

    private String status;

    private Integer sortOrder;

    private String changeReason;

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
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
