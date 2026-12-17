package com.bory.gad.dorm.residence.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("gad_dormitory_checkout_application")
public class DormCheckoutApplication {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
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
    private String status;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private String confirmComment;
    private LocalDateTime actualCheckoutAt;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getConfirmComment() { return confirmComment; }
    public void setConfirmComment(String confirmComment) { this.confirmComment = confirmComment; }
    public LocalDateTime getActualCheckoutAt() { return actualCheckoutAt; }
    public void setActualCheckoutAt(LocalDateTime actualCheckoutAt) { this.actualCheckoutAt = actualCheckoutAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
