package com.bory.gad.dorm.residence.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("gad_dormitory_application")
public class DormApplication {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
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
    private String status;
    private LocalDateTime submittedAt;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private String confirmResult;
    private String confirmComment;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getConfirmResult() { return confirmResult; }
    public void setConfirmResult(String confirmResult) { this.confirmResult = confirmResult; }
    public String getConfirmComment() { return confirmComment; }
    public void setConfirmComment(String confirmComment) { this.confirmComment = confirmComment; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
