package com.bory.gad.dorm.maintenance.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 宿舍维修单新增/修改（仅基础信息，状态流转走动作接口）。 */
public class DormMaintenanceUpsertRequest {

    private Long companyId;
    private String maintenanceNo;
    private Long buildingId;
    private Long roomId;
    private Long facilityId;
    private Long applicantEmployeeId;
    private String applicantName;
    private String maintenanceType;
    private String priority;
    private String problemDescription;
    private LocalDateTime reportedAt;
    private LocalDateTime plannedStartAt;
    private BigDecimal estimatedCost;
    private BigDecimal actualCost;
    private String currencyCode;
    private String reason;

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
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public BigDecimal getEstimatedCost() { return estimatedCost; }
    public void setEstimatedCost(BigDecimal estimatedCost) { this.estimatedCost = estimatedCost; }
    public BigDecimal getActualCost() { return actualCost; }
    public void setActualCost(BigDecimal actualCost) { this.actualCost = actualCost; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
