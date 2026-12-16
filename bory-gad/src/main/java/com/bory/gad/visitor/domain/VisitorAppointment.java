package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客来访单（表 gad_visitor_appointment）。
 *
 * <p>来访事实只有一张表：05.2 来访预约、05.3 来访申请与临时来访（WALK_IN）是它的三种来源。
 */
@TableName("gad_visitor_appointment")
public class VisitorAppointment implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String STATUS_ARRIVED = "ARRIVED";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_NO_SHOW = "NO_SHOW";

    public static final String SOURCE_APPOINTMENT = "APPOINTMENT";

    public static final String SOURCE_APPLICATION = "APPLICATION";

    public static final String SOURCE_WALK_IN = "WALK_IN";

    public static final String RESULT_APPROVED = "APPROVED";

    public static final String RESULT_REJECTED = "REJECTED";

    public static final String RESULT_RETURNED = "RETURNED";

    public static final String TYPE_NORMAL = "NORMAL";

    public static final String TYPE_MEETING = "MEETING";

    public static final String TYPE_INTERVIEW = "INTERVIEW";

    public static final String TYPE_DELIVERY = "DELIVERY";

    public static final String TYPE_SERVICE = "SERVICE";

    public static final String TYPE_OTHER = "OTHER";

    public static final String DEFAULT_APPOINTMENT_TYPE = "NORMAL";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_APPOINTMENT";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("appointment_no")
    private String appointmentNo;

    @TableField("source_type")
    private String sourceType;

    @TableField("appointment_type")
    private String appointmentType;

    @TableField("visit_subject")
    private String visitSubject;

    @TableField("visit_purpose")
    private String visitPurpose;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("visitor_name")
    private String visitorName;

    @TableField("visitor_mobile")
    private String visitorMobile;

    @TableField("visitor_org_name")
    private String visitorOrgName;

    @TableField("visitor_count")
    private Integer visitorCount;

    @TableField("host_employee_id")
    private Long hostEmployeeId;

    @TableField("host_dept_id")
    private Long hostDeptId;

    @TableField("reception_dept_id")
    private Long receptionDeptId;

    @TableField("expected_arrival_at")
    private LocalDateTime expectedArrivalAt;

    @TableField("expected_leave_at")
    private LocalDateTime expectedLeaveAt;

    @TableField("visit_location_id")
    private Long visitLocationId;

    @TableField("entry_gate_location_id")
    private Long entryGateLocationId;

    @TableField("meeting_id")
    private Long meetingId;

    @TableField("status")
    private String status;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("confirm_result")
    private String confirmResult;

    @TableField("confirm_comment")
    private String confirmComment;

    @TableField("cancel_reason")
    private String cancelReason;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getAppointmentNo() { return appointmentNo; }
    public void setAppointmentNo(String appointmentNo) { this.appointmentNo = appointmentNo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getAppointmentType() { return appointmentType; }
    public void setAppointmentType(String appointmentType) { this.appointmentType = appointmentType; }
    public String getVisitSubject() { return visitSubject; }
    public void setVisitSubject(String visitSubject) { this.visitSubject = visitSubject; }
    public String getVisitPurpose() { return visitPurpose; }
    public void setVisitPurpose(String visitPurpose) { this.visitPurpose = visitPurpose; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorMobile() { return visitorMobile; }
    public void setVisitorMobile(String visitorMobile) { this.visitorMobile = visitorMobile; }
    public String getVisitorOrgName() { return visitorOrgName; }
    public void setVisitorOrgName(String visitorOrgName) { this.visitorOrgName = visitorOrgName; }
    public Integer getVisitorCount() { return visitorCount; }
    public void setVisitorCount(Integer visitorCount) { this.visitorCount = visitorCount; }
    public Long getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(Long hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public Long getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(Long hostDeptId) { this.hostDeptId = hostDeptId; }
    public Long getReceptionDeptId() { return receptionDeptId; }
    public void setReceptionDeptId(Long receptionDeptId) { this.receptionDeptId = receptionDeptId; }
    public LocalDateTime getExpectedArrivalAt() { return expectedArrivalAt; }
    public void setExpectedArrivalAt(LocalDateTime expectedArrivalAt) { this.expectedArrivalAt = expectedArrivalAt; }
    public LocalDateTime getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(LocalDateTime expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public Long getVisitLocationId() { return visitLocationId; }
    public void setVisitLocationId(Long visitLocationId) { this.visitLocationId = visitLocationId; }
    public Long getEntryGateLocationId() { return entryGateLocationId; }
    public void setEntryGateLocationId(Long entryGateLocationId) { this.entryGateLocationId = entryGateLocationId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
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
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
