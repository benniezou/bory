package com.bory.gad.dorm.residence.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DormAllocationUpsertRequest {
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
    private String allocationType;
    private BigDecimal rentAmount;
    private BigDecimal serviceFeeAmount;
    private String currencyCode;
    private String remark;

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
    public String getAllocationType() { return allocationType; }
    public void setAllocationType(String allocationType) { this.allocationType = allocationType; }
    public BigDecimal getRentAmount() { return rentAmount; }
    public void setRentAmount(BigDecimal rentAmount) { this.rentAmount = rentAmount; }
    public BigDecimal getServiceFeeAmount() { return serviceFeeAmount; }
    public void setServiceFeeAmount(BigDecimal serviceFeeAmount) { this.serviceFeeAmount = serviceFeeAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
