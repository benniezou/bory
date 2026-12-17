package com.bory.gad.dorm.residence.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("gad_dormitory_allocation")
public class DormAllocation {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long companyId;
    private String allocationNo;
    private Long applicationId;
    private Long employeeId;
    private String employeeName;
    private Long departmentId;
    private Long buildingId;
    private Long roomId;
    private Long bedId;
    private LocalDate plannedCheckinDate;
    private LocalDate plannedCheckoutDate;
    private LocalDateTime actualCheckinAt;
    private LocalDateTime actualCheckoutAt;
    private String allocationType;
    private BigDecimal rentAmount;
    private BigDecimal serviceFeeAmount;
    private String currencyCode;
    private String status;
    private Long allocatedBy;
    private LocalDateTime allocatedAt;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getAllocationNo() { return allocationNo; }
    public void setAllocationNo(String allocationNo) { this.allocationNo = allocationNo; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getBedId() { return bedId; }
    public void setBedId(Long bedId) { this.bedId = bedId; }
    public LocalDate getPlannedCheckinDate() { return plannedCheckinDate; }
    public void setPlannedCheckinDate(LocalDate plannedCheckinDate) { this.plannedCheckinDate = plannedCheckinDate; }
    public LocalDate getPlannedCheckoutDate() { return plannedCheckoutDate; }
    public void setPlannedCheckoutDate(LocalDate plannedCheckoutDate) { this.plannedCheckoutDate = plannedCheckoutDate; }
    public LocalDateTime getActualCheckinAt() { return actualCheckinAt; }
    public void setActualCheckinAt(LocalDateTime actualCheckinAt) { this.actualCheckinAt = actualCheckinAt; }
    public LocalDateTime getActualCheckoutAt() { return actualCheckoutAt; }
    public void setActualCheckoutAt(LocalDateTime actualCheckoutAt) { this.actualCheckoutAt = actualCheckoutAt; }
    public String getAllocationType() { return allocationType; }
    public void setAllocationType(String allocationType) { this.allocationType = allocationType; }
    public BigDecimal getRentAmount() { return rentAmount; }
    public void setRentAmount(BigDecimal rentAmount) { this.rentAmount = rentAmount; }
    public BigDecimal getServiceFeeAmount() { return serviceFeeAmount; }
    public void setServiceFeeAmount(BigDecimal serviceFeeAmount) { this.serviceFeeAmount = serviceFeeAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getAllocatedBy() { return allocatedBy; }
    public void setAllocatedBy(Long allocatedBy) { this.allocatedBy = allocatedBy; }
    public LocalDateTime getAllocatedAt() { return allocatedAt; }
    public void setAllocatedAt(LocalDateTime allocatedAt) { this.allocatedAt = allocatedAt; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
