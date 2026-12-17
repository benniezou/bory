package com.bory.gad.dorm.residence.dto;

import java.time.LocalDate;

public class DormApplicationUpsertRequest {
    private Long companyId;
    private String applicationNo;
    private Long employeeId;
    private String employeeName;
    private Long departmentId;
    private String departmentName;
    private String employeeType;
    private String gender;
    private String applicationType;
    private Long requestedBuildingId;
    private Long requestedRoomTypeId;
    private LocalDate requestedCheckinDate;
    private LocalDate requestedCheckoutDate;
    private String applicationReason;
    private String emergencyContact;
    private String emergencyMobile;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public String getEmployeeType() { return employeeType; }
    public void setEmployeeType(String employeeType) { this.employeeType = employeeType; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public Long getRequestedBuildingId() { return requestedBuildingId; }
    public void setRequestedBuildingId(Long requestedBuildingId) { this.requestedBuildingId = requestedBuildingId; }
    public Long getRequestedRoomTypeId() { return requestedRoomTypeId; }
    public void setRequestedRoomTypeId(Long requestedRoomTypeId) { this.requestedRoomTypeId = requestedRoomTypeId; }
    public LocalDate getRequestedCheckinDate() { return requestedCheckinDate; }
    public void setRequestedCheckinDate(LocalDate requestedCheckinDate) { this.requestedCheckinDate = requestedCheckinDate; }
    public LocalDate getRequestedCheckoutDate() { return requestedCheckoutDate; }
    public void setRequestedCheckoutDate(LocalDate requestedCheckoutDate) { this.requestedCheckoutDate = requestedCheckoutDate; }
    public String getApplicationReason() { return applicationReason; }
    public void setApplicationReason(String applicationReason) { this.applicationReason = applicationReason; }
    public String getEmergencyContact() { return emergencyContact; }
    public void setEmergencyContact(String emergencyContact) { this.emergencyContact = emergencyContact; }
    public String getEmergencyMobile() { return emergencyMobile; }
    public void setEmergencyMobile(String emergencyMobile) { this.emergencyMobile = emergencyMobile; }
}
