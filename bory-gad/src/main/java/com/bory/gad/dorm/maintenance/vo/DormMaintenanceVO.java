package com.bory.gad.dorm.maintenance.vo;

/** 宿舍维修单视图（ID/金额/时间统一按字符串输出，避免 JS 精度损失）。 */
public class DormMaintenanceVO {

    private String id;
    private String companyId;
    private String maintenanceNo;
    private String buildingId;
    private String roomId;
    private String facilityId;
    private String applicantEmployeeId;
    private String applicantName;
    private String maintenanceType;
    private String priority;
    private String problemDescription;
    private String reportedAt;
    private String assignedTo;
    private String serviceProviderId;
    private String plannedStartAt;
    private String actualStartAt;
    private String completedAt;
    private String maintenanceResult;
    private String estimatedCost;
    private String actualCost;
    private String currencyCode;
    private String status;
    private String verifiedBy;
    private String verifiedAt;
    private String verificationResult;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getMaintenanceNo() { return maintenanceNo; }
    public void setMaintenanceNo(String maintenanceNo) { this.maintenanceNo = maintenanceNo; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getFacilityId() { return facilityId; }
    public void setFacilityId(String facilityId) { this.facilityId = facilityId; }
    public String getApplicantEmployeeId() { return applicantEmployeeId; }
    public void setApplicantEmployeeId(String applicantEmployeeId) { this.applicantEmployeeId = applicantEmployeeId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public String getMaintenanceType() { return maintenanceType; }
    public void setMaintenanceType(String maintenanceType) { this.maintenanceType = maintenanceType; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public String getReportedAt() { return reportedAt; }
    public void setReportedAt(String reportedAt) { this.reportedAt = reportedAt; }
    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }
    public String getServiceProviderId() { return serviceProviderId; }
    public void setServiceProviderId(String serviceProviderId) { this.serviceProviderId = serviceProviderId; }
    public String getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(String plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public String getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(String actualStartAt) { this.actualStartAt = actualStartAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getMaintenanceResult() { return maintenanceResult; }
    public void setMaintenanceResult(String maintenanceResult) { this.maintenanceResult = maintenanceResult; }
    public String getEstimatedCost() { return estimatedCost; }
    public void setEstimatedCost(String estimatedCost) { this.estimatedCost = estimatedCost; }
    public String getActualCost() { return actualCost; }
    public void setActualCost(String actualCost) { this.actualCost = actualCost; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getVerificationResult() { return verificationResult; }
    public void setVerificationResult(String verificationResult) { this.verificationResult = verificationResult; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
