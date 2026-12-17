package com.bory.gad.dorm.inspection.vo;

/** 宿舍检查执行记录视图。 */
public class DormInspectionVO {

    private String id;
    private String companyId;
    private String inspectionNo;
    private String planId;
    private String buildingId;
    private String floorId;
    private String roomId;
    private String inspectionType;
    private String inspectionAt;
    private String inspectorEmployeeId;
    private String inspectedEmployeeId;
    private String totalScore;
    private String inspectionResult;
    private String overallRemark;
    private String verifiedBy;
    private String verifiedAt;
    private String status;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getInspectionNo() { return inspectionNo; }
    public void setInspectionNo(String inspectionNo) { this.inspectionNo = inspectionNo; }
    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public String getFloorId() { return floorId; }
    public void setFloorId(String floorId) { this.floorId = floorId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public String getInspectionAt() { return inspectionAt; }
    public void setInspectionAt(String inspectionAt) { this.inspectionAt = inspectionAt; }
    public String getInspectorEmployeeId() { return inspectorEmployeeId; }
    public void setInspectorEmployeeId(String inspectorEmployeeId) { this.inspectorEmployeeId = inspectorEmployeeId; }
    public String getInspectedEmployeeId() { return inspectedEmployeeId; }
    public void setInspectedEmployeeId(String inspectedEmployeeId) { this.inspectedEmployeeId = inspectedEmployeeId; }
    public String getTotalScore() { return totalScore; }
    public void setTotalScore(String totalScore) { this.totalScore = totalScore; }
    public String getInspectionResult() { return inspectionResult; }
    public void setInspectionResult(String inspectionResult) { this.inspectionResult = inspectionResult; }
    public String getOverallRemark() { return overallRemark; }
    public void setOverallRemark(String overallRemark) { this.overallRemark = overallRemark; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
