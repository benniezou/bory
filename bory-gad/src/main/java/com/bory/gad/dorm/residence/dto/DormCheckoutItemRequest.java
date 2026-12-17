package com.bory.gad.dorm.residence.dto;

import java.math.BigDecimal;

public class DormCheckoutItemRequest {
    private String itemType;
    private String itemName;
    private BigDecimal expectedQuantity;
    private BigDecimal actualQuantity;
    private String itemCondition;
    private BigDecimal deductionAmount;
    private String inspectionNote;

    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public BigDecimal getExpectedQuantity() { return expectedQuantity; }
    public void setExpectedQuantity(BigDecimal expectedQuantity) { this.expectedQuantity = expectedQuantity; }
    public BigDecimal getActualQuantity() { return actualQuantity; }
    public void setActualQuantity(BigDecimal actualQuantity) { this.actualQuantity = actualQuantity; }
    public String getItemCondition() { return itemCondition; }
    public void setItemCondition(String itemCondition) { this.itemCondition = itemCondition; }
    public BigDecimal getDeductionAmount() { return deductionAmount; }
    public void setDeductionAmount(BigDecimal deductionAmount) { this.deductionAmount = deductionAmount; }
    public String getInspectionNote() { return inspectionNote; }
    public void setInspectionNote(String inspectionNote) { this.inspectionNote = inspectionNote; }
}
