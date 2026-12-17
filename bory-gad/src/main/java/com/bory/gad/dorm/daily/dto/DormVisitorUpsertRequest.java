package com.bory.gad.dorm.daily.dto;

import java.time.LocalDateTime;

/** 宿舍访客登记新增/修改（仅 REGISTERED 状态可编辑基础信息，状态流转走动作接口）。 */
public class DormVisitorUpsertRequest {

    private Long companyId;
    private String visitorRecordNo;
    private Long residentEmployeeId;
    private String visitorName;
    private String visitorMobile;
    private String visitorOrg;
    private String relationshipDesc;
    private Long buildingId;
    private Long roomId;
    private String visitReason;
    private LocalDateTime expectedArrivalAt;
    private Long recordedBy;
    private String remark;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getVisitorRecordNo() { return visitorRecordNo; }
    public void setVisitorRecordNo(String visitorRecordNo) { this.visitorRecordNo = visitorRecordNo; }
    public Long getResidentEmployeeId() { return residentEmployeeId; }
    public void setResidentEmployeeId(Long residentEmployeeId) { this.residentEmployeeId = residentEmployeeId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorMobile() { return visitorMobile; }
    public void setVisitorMobile(String visitorMobile) { this.visitorMobile = visitorMobile; }
    public String getVisitorOrg() { return visitorOrg; }
    public void setVisitorOrg(String visitorOrg) { this.visitorOrg = visitorOrg; }
    public String getRelationshipDesc() { return relationshipDesc; }
    public void setRelationshipDesc(String relationshipDesc) { this.relationshipDesc = relationshipDesc; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public LocalDateTime getExpectedArrivalAt() { return expectedArrivalAt; }
    public void setExpectedArrivalAt(LocalDateTime expectedArrivalAt) { this.expectedArrivalAt = expectedArrivalAt; }
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
