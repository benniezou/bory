package com.bory.gad.resource.allocation.vo;

/** 办公资源交接明细视图。 */
public class ResourceHandoverLineVO {

    private String id;

    private String handoverId;

    private Integer lineNo;

    private String resourceId;

    private String allocationId;

    private String handoverQty;

    private String beforeStatus;

    private String afterStatus;

    private String conditionNote;

    private Integer receiverConfirmed;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getHandoverId() { return handoverId; }
    public void setHandoverId(String handoverId) { this.handoverId = handoverId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public String getHandoverQty() { return handoverQty; }
    public void setHandoverQty(String handoverQty) { this.handoverQty = handoverQty; }
    public String getBeforeStatus() { return beforeStatus; }
    public void setBeforeStatus(String beforeStatus) { this.beforeStatus = beforeStatus; }
    public String getAfterStatus() { return afterStatus; }
    public void setAfterStatus(String afterStatus) { this.afterStatus = afterStatus; }
    public String getConditionNote() { return conditionNote; }
    public void setConditionNote(String conditionNote) { this.conditionNote = conditionNote; }
    public Integer getReceiverConfirmed() { return receiverConfirmed; }
    public void setReceiverConfirmed(Integer receiverConfirmed) { this.receiverConfirmed = receiverConfirmed; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
