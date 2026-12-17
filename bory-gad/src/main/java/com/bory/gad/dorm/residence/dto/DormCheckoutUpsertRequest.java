package com.bory.gad.dorm.residence.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class DormCheckoutUpsertRequest {
    private Long companyId;
    private String checkoutNo;
    private Long allocationId;
    private Long employeeId;
    private LocalDateTime plannedCheckoutAt;
    private String checkoutReason;
    private Integer keyReturned;
    private Integer cardReturned;
    private Integer belongingsRemoved;
    private String roomInspectionStatus;
    private String damageDescription;
    private BigDecimal deductionAmount;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCheckoutNo() { return checkoutNo; }
    public void setCheckoutNo(String checkoutNo) { this.checkoutNo = checkoutNo; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public LocalDateTime getPlannedCheckoutAt() { return plannedCheckoutAt; }
    public void setPlannedCheckoutAt(LocalDateTime plannedCheckoutAt) { this.plannedCheckoutAt = plannedCheckoutAt; }
    public String getCheckoutReason() { return checkoutReason; }
    public void setCheckoutReason(String checkoutReason) { this.checkoutReason = checkoutReason; }
    public Integer getKeyReturned() { return keyReturned; }
    public void setKeyReturned(Integer keyReturned) { this.keyReturned = keyReturned; }
    public Integer getCardReturned() { return cardReturned; }
    public void setCardReturned(Integer cardReturned) { this.cardReturned = cardReturned; }
    public Integer getBelongingsRemoved() { return belongingsRemoved; }
    public void setBelongingsRemoved(Integer belongingsRemoved) { this.belongingsRemoved = belongingsRemoved; }
    public String getRoomInspectionStatus() { return roomInspectionStatus; }
    public void setRoomInspectionStatus(String roomInspectionStatus) { this.roomInspectionStatus = roomInspectionStatus; }
    public String getDamageDescription() { return damageDescription; }
    public void setDamageDescription(String damageDescription) { this.damageDescription = damageDescription; }
    public BigDecimal getDeductionAmount() { return deductionAmount; }
    public void setDeductionAmount(BigDecimal deductionAmount) { this.deductionAmount = deductionAmount; }
}
