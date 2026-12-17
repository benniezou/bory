package com.bory.gad.dorm.daily.vo;

/** 宿舍访客登记视图（ID/时间统一按字符串输出，避免 JS 精度损失）。 */
public class DormVisitorVO {

    private String id;
    private String companyId;
    private String visitorRecordNo;
    private String residentEmployeeId;
    private String visitorName;
    private String visitorMobile;
    private String visitorOrg;
    private String relationshipDesc;
    private String buildingId;
    private String roomId;
    private String visitReason;
    private String expectedArrivalAt;
    private String actualArrivalAt;
    private String actualLeaveAt;
    private String status;
    private String confirmedBy;
    private String confirmedAt;
    private String recordedBy;
    private String remark;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getVisitorRecordNo() { return visitorRecordNo; }
    public void setVisitorRecordNo(String visitorRecordNo) { this.visitorRecordNo = visitorRecordNo; }
    public String getResidentEmployeeId() { return residentEmployeeId; }
    public void setResidentEmployeeId(String residentEmployeeId) { this.residentEmployeeId = residentEmployeeId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorMobile() { return visitorMobile; }
    public void setVisitorMobile(String visitorMobile) { this.visitorMobile = visitorMobile; }
    public String getVisitorOrg() { return visitorOrg; }
    public void setVisitorOrg(String visitorOrg) { this.visitorOrg = visitorOrg; }
    public String getRelationshipDesc() { return relationshipDesc; }
    public void setRelationshipDesc(String relationshipDesc) { this.relationshipDesc = relationshipDesc; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public String getExpectedArrivalAt() { return expectedArrivalAt; }
    public void setExpectedArrivalAt(String expectedArrivalAt) { this.expectedArrivalAt = expectedArrivalAt; }
    public String getActualArrivalAt() { return actualArrivalAt; }
    public void setActualArrivalAt(String actualArrivalAt) { this.actualArrivalAt = actualArrivalAt; }
    public String getActualLeaveAt() { return actualLeaveAt; }
    public void setActualLeaveAt(String actualLeaveAt) { this.actualLeaveAt = actualLeaveAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
