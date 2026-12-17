package com.bory.gad.dorm.daily.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 宿舍访客登记（gad_dormitory_visitor）。
 */
@TableName("gad_dormitory_visitor")
public class DormVisitor implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("visitor_record_no")
    private String visitorRecordNo;

    @TableField("resident_employee_id")
    private Long residentEmployeeId;

    @TableField("visitor_name")
    private String visitorName;

    @TableField("visitor_mobile")
    private String visitorMobile;

    @TableField("visitor_org")
    private String visitorOrg;

    @TableField("relationship_desc")
    private String relationshipDesc;

    @TableField("building_id")
    private Long buildingId;

    @TableField("room_id")
    private Long roomId;

    @TableField("visit_reason")
    private String visitReason;

    @TableField("expected_arrival_at")
    private LocalDateTime expectedArrivalAt;

    @TableField("actual_arrival_at")
    private LocalDateTime actualArrivalAt;

    @TableField("actual_leave_at")
    private LocalDateTime actualLeaveAt;

    @TableField("status")
    private String status;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("recorded_by")
    private Long recordedBy;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public LocalDateTime getActualArrivalAt() { return actualArrivalAt; }
    public void setActualArrivalAt(LocalDateTime actualArrivalAt) { this.actualArrivalAt = actualArrivalAt; }
    public LocalDateTime getActualLeaveAt() { return actualLeaveAt; }
    public void setActualLeaveAt(LocalDateTime actualLeaveAt) { this.actualLeaveAt = actualLeaveAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
