package com.bory.gad.affair.inspection.vo;

/** 行政巡检项目视图。 */
public class InspectionItemVO {

    private String id;

    private String planId;

    private String itemCode;

    private String itemName;

    private String itemDescription;

    private String valueRange;

    private String resultType;

    private Integer requiredFlag;

    private String failureSeverity;

    private Integer sortOrder;

    private String status;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemDescription() { return itemDescription; }
    public void setItemDescription(String itemDescription) { this.itemDescription = itemDescription; }
    public String getValueRange() { return valueRange; }
    public void setValueRange(String valueRange) { this.valueRange = valueRange; }
    public String getResultType() { return resultType; }
    public void setResultType(String resultType) { this.resultType = resultType; }
    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }
    public String getFailureSeverity() { return failureSeverity; }
    public void setFailureSeverity(String failureSeverity) { this.failureSeverity = failureSeverity; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
