package com.bory.gad.canteen.meal.vo;

/** 就餐记录菜品明细视图。 */
public class CanteenMealRecordLineVO {

    private String id;
    private String mealRecordId;
    private String lineNo;
    private String dishId;
    private String dishCodeSnapshot;
    private String dishNameSnapshot;
    private String quantity;
    private String unitPrice;
    private String grossAmount;
    private String subsidyAmount;
    private String payableAmount;
    private String currencyCode;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMealRecordId() { return mealRecordId; }
    public void setMealRecordId(String mealRecordId) { this.mealRecordId = mealRecordId; }
    public String getLineNo() { return lineNo; }
    public void setLineNo(String lineNo) { this.lineNo = lineNo; }
    public String getDishId() { return dishId; }
    public void setDishId(String dishId) { this.dishId = dishId; }
    public String getDishCodeSnapshot() { return dishCodeSnapshot; }
    public void setDishCodeSnapshot(String dishCodeSnapshot) { this.dishCodeSnapshot = dishCodeSnapshot; }
    public String getDishNameSnapshot() { return dishNameSnapshot; }
    public void setDishNameSnapshot(String dishNameSnapshot) { this.dishNameSnapshot = dishNameSnapshot; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitPrice() { return unitPrice; }
    public void setUnitPrice(String unitPrice) { this.unitPrice = unitPrice; }
    public String getGrossAmount() { return grossAmount; }
    public void setGrossAmount(String grossAmount) { this.grossAmount = grossAmount; }
    public String getSubsidyAmount() { return subsidyAmount; }
    public void setSubsidyAmount(String subsidyAmount) { this.subsidyAmount = subsidyAmount; }
    public String getPayableAmount() { return payableAmount; }
    public void setPayableAmount(String payableAmount) { this.payableAmount = payableAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
