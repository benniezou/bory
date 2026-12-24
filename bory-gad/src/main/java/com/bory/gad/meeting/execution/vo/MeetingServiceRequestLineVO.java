package com.bory.gad.meeting.execution.vo;

/** 会议服务申请明细视图。 */
public class MeetingServiceRequestLineVO {

    private String id;

    private String requestId;

    private Integer lineNo;

    private String itemType;

    private String resourceId;

    private String itemName;

    private String specification;

    private String quantity;

    private String unitCode;

    private String estimatedUnitPrice;

    private String actualAmount;

    private String remark;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getEstimatedUnitPrice() { return estimatedUnitPrice; }
    public void setEstimatedUnitPrice(String estimatedUnitPrice) { this.estimatedUnitPrice = estimatedUnitPrice; }
    public String getActualAmount() { return actualAmount; }
    public void setActualAmount(String actualAmount) { this.actualAmount = actualAmount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
