package com.bory.gad.canteen.base.vo;

/** 菜单明细视图。 */
public class CanteenMenuLineVO {

    private String id;

    private String menuId;

    private String canteenId;

    private String mealPeriodId;

    private String dishId;

    private String serviceDate;

    private String plannedQuantity;

    private String salePrice;

    private String currencyCode;

    private String availableQuantity;

    private String soldQuantity;

    private String lineStatus;

    private Integer sortOrder;

    private String remark;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMenuId() { return menuId; }
    public void setMenuId(String menuId) { this.menuId = menuId; }
    public String getCanteenId() { return canteenId; }
    public void setCanteenId(String canteenId) { this.canteenId = canteenId; }
    public String getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(String mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public String getDishId() { return dishId; }
    public void setDishId(String dishId) { this.dishId = dishId; }
    public String getServiceDate() { return serviceDate; }
    public void setServiceDate(String serviceDate) { this.serviceDate = serviceDate; }
    public String getPlannedQuantity() { return plannedQuantity; }
    public void setPlannedQuantity(String plannedQuantity) { this.plannedQuantity = plannedQuantity; }
    public String getSalePrice() { return salePrice; }
    public void setSalePrice(String salePrice) { this.salePrice = salePrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getAvailableQuantity() { return availableQuantity; }
    public void setAvailableQuantity(String availableQuantity) { this.availableQuantity = availableQuantity; }
    public String getSoldQuantity() { return soldQuantity; }
    public void setSoldQuantity(String soldQuantity) { this.soldQuantity = soldQuantity; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
