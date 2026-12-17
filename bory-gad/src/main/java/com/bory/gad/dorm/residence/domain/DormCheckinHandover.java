package com.bory.gad.dorm.residence.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("gad_dormitory_checkin_handover")
public class DormCheckinHandover {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long companyId;
    private String handoverNo;
    private Long allocationId;
    private Long employeeId;
    private LocalDateTime handoverAt;
    private Integer keyCount;
    private Integer cardCount;
    private String facilitySnapshot;
    private String roomCondition;
    private Integer employeeConfirmed;
    private LocalDateTime employeeConfirmedAt;
    private Long handedOverBy;
    private Long receivedBy;
    private String remark;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public Integer getEmployeeConfirmed() { return employeeConfirmed; }
    public void setEmployeeConfirmed(Integer employeeConfirmed) { this.employeeConfirmed = employeeConfirmed; }
    public LocalDateTime getEmployeeConfirmedAt() { return employeeConfirmedAt; }
    public void setEmployeeConfirmedAt(LocalDateTime employeeConfirmedAt) { this.employeeConfirmedAt = employeeConfirmedAt; }
    public Long getHandedOverBy() { return handedOverBy; }
    public void setHandedOverBy(Long handedOverBy) { this.handedOverBy = handedOverBy; }
    public Long getReceivedBy() { return receivedBy; }
    public void setReceivedBy(Long receivedBy) { this.receivedBy = receivedBy; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
