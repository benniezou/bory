package com.bory.gad.dorm.maintenance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD 宿舍维修申请（gad_dormitory_maintenance）。
 */
@TableName("gad_dormitory_maintenance")
public class DormMaintenance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("maintenance_no")
    private String maintenanceNo;

    @TableField("building_id")
    private Long buildingId;

    @TableField("room_id")
    private Long roomId;

    @TableField("facility_id")
    private Long facilityId;

    @TableField("applicant_employee_id")
    private Long applicantEmployeeId;

    @TableField("applicant_name")
    private String applicantName;

    @TableField("maintenance_type")
    private String maintenanceType;

    @TableField("priority")
    private String priority;

    @TableField("problem_description")
    private String problemDescription;

    @TableField("reported_at")
    private LocalDateTime reportedAt;

    @TableField("assigned_to")
    private Long assignedTo;

    @TableField("service_provider_id")
    private Long serviceProviderId;

    @TableField("planned_start_at")
    private LocalDateTime plannedStartAt;

    @TableField("actual_start_at")
    private LocalDateTime actualStartAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("maintenance_result")
    private String maintenanceResult;

    @TableField("estimated_cost")
    private BigDecimal estimatedCost;

    @TableField("actual_cost")
    private BigDecimal actualCost;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("status")
    private String status;

    @TableField("verified_by")
    private Long verifiedBy;

    @TableField("verified_at")
    private LocalDateTime verifiedAt;

    @TableField("verification_result")
    private String verificationResult;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMaintenanceNo() { return maintenanceNo; }
    public void setMaintenanceNo(String maintenanceNo) { this.maintenanceNo = maintenanceNo; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getFacilityId() { return facilityId; }
    public void setFacilityId(Long facilityId) { this.facilityId = facilityId; }
    public Long getApplicantEmployeeId() { return applicantEmployeeId; }
    public void setApplicantEmployeeId(Long applicantEmployeeId) { this.applicantEmployeeId = applicantEmployeeId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public String getMaintenanceType() { return maintenanceType; }
    public void setMaintenanceType(String maintenanceType) { this.maintenanceType = maintenanceType; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public LocalDateTime getReportedAt() { return reportedAt; }
    public void setReportedAt(LocalDateTime reportedAt) { this.reportedAt = reportedAt; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public Long getServiceProviderId() { return serviceProviderId; }
    public void setServiceProviderId(Long serviceProviderId) { this.serviceProviderId = serviceProviderId; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getMaintenanceResult() { return maintenanceResult; }
    public void setMaintenanceResult(String maintenanceResult) { this.maintenanceResult = maintenanceResult; }
    public BigDecimal getEstimatedCost() { return estimatedCost; }
    public void setEstimatedCost(BigDecimal estimatedCost) { this.estimatedCost = estimatedCost; }
    public BigDecimal getActualCost() { return actualCost; }
    public void setActualCost(BigDecimal actualCost) { this.actualCost = actualCost; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getVerificationResult() { return verificationResult; }
    public void setVerificationResult(String verificationResult) { this.verificationResult = verificationResult; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
