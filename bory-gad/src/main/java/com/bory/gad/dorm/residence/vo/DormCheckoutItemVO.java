package com.bory.gad.dorm.residence.vo;

/** 退宿物品核对明细视图。 */
public class DormCheckoutItemVO {

    private String id;
    private String checkoutApplicationId;
    private String itemType;
    private String itemName;
    private String expectedQuantity;
    private String actualQuantity;
    private String itemCondition;
    private String deductionAmount;
    private String inspectionNote;
    private String checkedBy;
    private String checkedAt;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCheckoutApplicationId() { return checkoutApplicationId; }
    public void setCheckoutApplicationId(String checkoutApplicationId) { this.checkoutApplicationId = checkoutApplicationId; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getExpectedQuantity() { return expectedQuantity; }
    public void setExpectedQuantity(String expectedQuantity) { this.expectedQuantity = expectedQuantity; }
    public String getActualQuantity() { return actualQuantity; }
    public void setActualQuantity(String actualQuantity) { this.actualQuantity = actualQuantity; }
    public String getItemCondition() { return itemCondition; }
    public void setItemCondition(String itemCondition) { this.itemCondition = itemCondition; }
    public String getDeductionAmount() { return deductionAmount; }
    public void setDeductionAmount(String deductionAmount) { this.deductionAmount = deductionAmount; }
    public String getInspectionNote() { return inspectionNote; }
    public void setInspectionNote(String inspectionNote) { this.inspectionNote = inspectionNote; }
    public String getCheckedBy() { return checkedBy; }
    public void setCheckedBy(String checkedBy) { this.checkedBy = checkedBy; }
    public String getCheckedAt() { return checkedAt; }
    public void setCheckedAt(String checkedAt) { this.checkedAt = checkedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
