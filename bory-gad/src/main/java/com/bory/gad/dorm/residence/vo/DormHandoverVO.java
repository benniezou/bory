package com.bory.gad.dorm.residence.vo;

/** 入住交接视图。 */
public class DormHandoverVO {

    private String id;
    private String companyId;
    private String handoverNo;
    private String allocationId;
    private String employeeId;
    private String handoverAt;
    private Integer keyCount;
    private Integer cardCount;
    private String facilitySnapshot;
    private String roomCondition;
    private Integer employeeConfirmed;
    private String employeeConfirmedAt;
    private String handedOverBy;
    private String receivedBy;
    private String remark;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getHandoverNo() { return handoverNo; }
    public void setHandoverNo(String handoverNo) { this.handoverNo = handoverNo; }
    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
    public String getHandoverAt() { return handoverAt; }
    public void setHandoverAt(String handoverAt) { this.handoverAt = handoverAt; }
    public Integer getKeyCount() { return keyCount; }
    public void setKeyCount(Integer keyCount) { this.keyCount = keyCount; }
    public Integer getCardCount() { return cardCount; }
    public void setCardCount(Integer cardCount) { this.cardCount = cardCount; }
    public String getFacilitySnapshot() { return facilitySnapshot; }
    public void setFacilitySnapshot(String facilitySnapshot) { this.facilitySnapshot = facilitySnapshot; }
    public String getRoomCondition() { return roomCondition; }
    public void setRoomCondition(String roomCondition) { this.roomCondition = roomCondition; }
    public Integer getEmployeeConfirmed() { return employeeConfirmed; }
    public void setEmployeeConfirmed(Integer employeeConfirmed) { this.employeeConfirmed = employeeConfirmed; }
    public String getEmployeeConfirmedAt() { return employeeConfirmedAt; }
    public void setEmployeeConfirmedAt(String employeeConfirmedAt) { this.employeeConfirmedAt = employeeConfirmedAt; }
    public String getHandedOverBy() { return handedOverBy; }
    public void setHandedOverBy(String handedOverBy) { this.handedOverBy = handedOverBy; }
    public String getReceivedBy() { return receivedBy; }
    public void setReceivedBy(String receivedBy) { this.receivedBy = receivedBy; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
