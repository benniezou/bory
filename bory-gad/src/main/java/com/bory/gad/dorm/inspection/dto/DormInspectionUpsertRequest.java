package com.bory.gad.dorm.inspection.dto;

import java.time.LocalDateTime;

/** 宿舍检查执行记录新增/修改（仅草稿可改基础信息）。 */
public class DormInspectionUpsertRequest {

    private Long id;
    private Long companyId;
    private String inspectionNo;
    private Long planId;
    private Long buildingId;
    private Long floorId;
    private Long roomId;
    private String inspectionType;
    private LocalDateTime inspectionAt;
    private Long inspectorEmployeeId;
    private Long inspectedEmployeeId;
    private String overallRemark;
    private String reason;
    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getInspectionNo() { return inspectionNo; }
    public void setInspectionNo(String inspectionNo) { this.inspectionNo = inspectionNo; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public LocalDateTime getInspectionAt() { return inspectionAt; }
    public void setInspectionAt(LocalDateTime inspectionAt) { this.inspectionAt = inspectionAt; }
    public Long getInspectorEmployeeId() { return inspectorEmployeeId; }
    public void setInspectorEmployeeId(Long inspectorEmployeeId) { this.inspectorEmployeeId = inspectorEmployeeId; }
    public Long getInspectedEmployeeId() { return inspectedEmployeeId; }
    public void setInspectedEmployeeId(Long inspectedEmployeeId) { this.inspectedEmployeeId = inspectedEmployeeId; }
    public String getOverallRemark() { return overallRemark; }
    public void setOverallRemark(String overallRemark) { this.overallRemark = overallRemark; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
