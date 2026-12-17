package com.bory.gad.dorm.inspection.vo;

/** 宿舍检查项目视图。 */
public class DormInspectionItemVO {

    private String id;
    private String planId;
    private String itemCode;
    private String itemName;
    private String itemCategory;
    private String checkDescription;
    private Integer scoringEnabled;
    private String maxScore;
    private Integer requiredFlag;
    private Integer sortOrder;
    private String status;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemCategory() { return itemCategory; }
    public void setItemCategory(String itemCategory) { this.itemCategory = itemCategory; }
    public String getCheckDescription() { return checkDescription; }
    public void setCheckDescription(String checkDescription) { this.checkDescription = checkDescription; }
    public Integer getScoringEnabled() { return scoringEnabled; }
    public void setScoringEnabled(Integer scoringEnabled) { this.scoringEnabled = scoringEnabled; }
    public String getMaxScore() { return maxScore; }
    public void setMaxScore(String maxScore) { this.maxScore = maxScore; }
    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
