package com.bory.gad.purchase.vo;

/** 库存流水视图（只读）：方向、数量、变动前后余额、来源业务穿透。 */
public class StockTransactionVO {

    private String id;

    private String companyId;

    private String transactionNo;

    private String transactionType;

    private String businessType;

    private String businessId;

    private String businessLineId;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String locationId;

    private String lotNo;

    /** IN/OUT */
    private String direction;

    private String quantity;

    private String unitCode;

    private String unitCost;

    private String amount;

    private String balanceBefore;

    private String balanceAfter;

    private String reversalOfId;

    private String transactionAt;

    private String operatorId;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getTransactionNo() { return transactionNo; }
    public void setTransactionNo(String transactionNo) { this.transactionNo = transactionNo; }
    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }
    public String getBusinessLineId() { return businessLineId; }
    public void setBusinessLineId(String businessLineId) { this.businessLineId = businessLineId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getUnitCost() { return unitCost; }
    public void setUnitCost(String unitCost) { this.unitCost = unitCost; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getBalanceBefore() { return balanceBefore; }
    public void setBalanceBefore(String balanceBefore) { this.balanceBefore = balanceBefore; }
    public String getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(String balanceAfter) { this.balanceAfter = balanceAfter; }
    public String getReversalOfId() { return reversalOfId; }
    public void setReversalOfId(String reversalOfId) { this.reversalOfId = reversalOfId; }
    public String getTransactionAt() { return transactionAt; }
    public void setTransactionAt(String transactionAt) { this.transactionAt = transactionAt; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
