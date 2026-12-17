package com.bory.gad.dorm.residence.dto;

import java.time.LocalDateTime;

public class DormHandoverCreateRequest {
    private Long companyId;
    private String handoverNo;
    private Long allocationId;
    private Long employeeId;
    private LocalDateTime handoverAt;
    private Integer keyCount;
    private Integer cardCount;
    private String facilitySnapshot;
    private String roomCondition;
    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getHandoverNo() { return handoverNo; }
    public void setHandoverNo(String handoverNo) { this.handoverNo = handoverNo; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public LocalDateTime getHandoverAt() { return handoverAt; }
    public void setHandoverAt(LocalDateTime handoverAt) { this.handoverAt = handoverAt; }
    public Integer getKeyCount() { return keyCount; }
    public void setKeyCount(Integer keyCount) { this.keyCount = keyCount; }
    public Integer getCardCount() { return cardCount; }
    public void setCardCount(Integer cardCount) { this.cardCount = cardCount; }
    public String getFacilitySnapshot() { return facilitySnapshot; }
    public void setFacilitySnapshot(String facilitySnapshot) { this.facilitySnapshot = facilitySnapshot; }
    public String getRoomCondition() { return roomCondition; }
    public void setRoomCondition(String roomCondition) { this.roomCondition = roomCondition; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
