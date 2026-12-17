package com.bory.gad.canteen.base.vo;

/** 餐次定义视图。 */
public class CanteenMealPeriodVO {

    private String id;

    private String companyId;

    private String canteenId;

    private String mealCode;

    private String mealName;

    private String mealType;

    private String serviceStartTime;

    private String serviceEndTime;

    private Integer bookingRequired;

    private Integer bookingCutoffMinutes;

    private String defaultPrice;

    private String currencyCode;

    private String status;

    private Integer sortOrder;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCanteenId() { return canteenId; }
    public void setCanteenId(String canteenId) { this.canteenId = canteenId; }
    public String getMealCode() { return mealCode; }
    public void setMealCode(String mealCode) { this.mealCode = mealCode; }
    public String getMealName() { return mealName; }
    public void setMealName(String mealName) { this.mealName = mealName; }
    public String getMealType() { return mealType; }
    public void setMealType(String mealType) { this.mealType = mealType; }
    public String getServiceStartTime() { return serviceStartTime; }
    public void setServiceStartTime(String serviceStartTime) { this.serviceStartTime = serviceStartTime; }
    public String getServiceEndTime() { return serviceEndTime; }
    public void setServiceEndTime(String serviceEndTime) { this.serviceEndTime = serviceEndTime; }
    public Integer getBookingRequired() { return bookingRequired; }
    public void setBookingRequired(Integer bookingRequired) { this.bookingRequired = bookingRequired; }
    public Integer getBookingCutoffMinutes() { return bookingCutoffMinutes; }
    public void setBookingCutoffMinutes(Integer bookingCutoffMinutes) { this.bookingCutoffMinutes = bookingCutoffMinutes; }
    public String getDefaultPrice() { return defaultPrice; }
    public void setDefaultPrice(String defaultPrice) { this.defaultPrice = defaultPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
