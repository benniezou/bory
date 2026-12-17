package com.bory.gad.canteen.meal.vo;

/** 就餐消费冲销视图。 */
public class CanteenMealReversalVO {

    private String id;
    private String companyId;
    private String reversalNo;
    private String mealRecordId;
    private String reversalAmount;
    private String currencyCode;
    private String reversalReason;
    private String reversalStatus;
    private String confirmedBy;
    private String confirmedAt;
    private String createdBy;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getReversalNo() { return reversalNo; }
    public void setReversalNo(String reversalNo) { this.reversalNo = reversalNo; }
    public String getMealRecordId() { return mealRecordId; }
    public void setMealRecordId(String mealRecordId) { this.mealRecordId = mealRecordId; }
    public String getReversalAmount() { return reversalAmount; }
    public void setReversalAmount(String reversalAmount) { this.reversalAmount = reversalAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public String getReversalStatus() { return reversalStatus; }
    public void setReversalStatus(String reversalStatus) { this.reversalStatus = reversalStatus; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
