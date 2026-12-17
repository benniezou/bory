package com.bory.gad.meeting.room.vo;

/** 会议室办公资源配置视图。 */
public class MeetingRoomResourceVO {

    private String id;

    private String companyId;

    private String roomId;

    private String resourceId;

    private String resourceRole;

    private String quantity;

    private Integer isRequired;

    private Integer isPermanent;

    private String validFrom;

    private String validTo;

    private String status;

    private String remark;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getResourceRole() { return resourceRole; }
    public void setResourceRole(String resourceRole) { this.resourceRole = resourceRole; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public Integer getIsPermanent() { return isPermanent; }
    public void setIsPermanent(Integer isPermanent) { this.isPermanent = isPermanent; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
