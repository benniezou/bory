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
 * <p>统一承载来访预约、来访申请、审核、入访登记、在厂、离访与通行证信息；
 * 来访人员明细见 gad_visitor_appointment_guest（仅 visitor_id 引用访客档案），
 * 物品与车辆分别见 gad_visitor_belonging / gad_visitor_vehicle 的 appointment_id。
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

    /** 已登记待入厂 */
    public static final String STATUS_CHECKED_IN = "CHECKED_IN";

    /** 在厂 */
    public static final String STATUS_IN_SITE = "IN_SITE";

    /** 已离访 */
    public static final String STATUS_CHECKED_OUT = "CHECKED_OUT";

    /** 异常 */
    public static final String STATUS_ABNORMAL = "ABNORMAL";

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

    public static final String PASS_STATUS_ISSUED = "ISSUED";

    public static final String PASS_STATUS_RETURNED = "RETURNED";

    public static final String PASS_STATUS_REVOKED = "REVOKED";

    public static final String PASS_STATUS_LOST = "LOST";

    public static final String PASS_STATUS_EXPIRED = "EXPIRED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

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

    @TableField("visit_reason")
    private String visitReason;

    @TableField("receptionist_id")
    private Long receptionistId;

    @TableField("actual_guest_count")
    private Integer actualGuestCount;

    @TableField("checkin_no")
    private String checkinNo;

    @TableField("checkin_at")
    private LocalDateTime checkinAt;

    @TableField("checkin_method")
    private String checkinMethod;

    @TableField("checkin_remark")
    private String checkinRemark;

    @TableField("identity_verified")
    private Integer identityVerified;

    @TableField("verified_by")
    private Long verifiedBy;

    @TableField("verified_at")
    private LocalDateTime verifiedAt;

    @TableField("checkout_no")
    private String checkoutNo;

    @TableField("checkout_at")
    private LocalDateTime checkoutAt;

    @TableField("checkout_gate_location_id")
    private Long checkoutGateLocationId;

    @TableField("checkout_method")
    private String checkoutMethod;

    @TableField("pass_returned")
    private Integer passReturned;

    @TableField("belongings_checked")
    private Integer belongingsChecked;

    @TableField("vehicle_checked")
    private Integer vehicleChecked;

    @TableField("host_confirmed")
    private Integer hostConfirmed;

    @TableField("checkout_operator_id")
    private Long checkoutOperatorId;

    @TableField("checkout_result")
    private String checkoutResult;

    @TableField("exception_note")
    private String exceptionNote;

    @TableField("pass_no")
    private String passNo;

    @TableField("pass_type")
    private String passType;

    @TableField("pass_card_no")
    private String passCardNo;

    @TableField("pass_issued_at")
    private LocalDateTime passIssuedAt;

    @TableField("pass_valid_from")
    private LocalDateTime passValidFrom;

    @TableField("pass_valid_to")
    private LocalDateTime passValidTo;

    @TableField("pass_status")
    private String passStatus;

    @TableField("pass_issued_by")
    private Long passIssuedBy;

    @TableField("pass_returned_at")
    private LocalDateTime passReturnedAt;

    @TableField("pass_returned_by")
    private Long passReturnedBy;

    @TableField("pass_revoked_at")
    private LocalDateTime passRevokedAt;

    @TableField("pass_revoked_by")
    private Long passRevokedBy;

    @TableField("pass_revoke_reason")
    private String passRevokeReason;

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
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public Long getReceptionistId() { return receptionistId; }
    public void setReceptionistId(Long receptionistId) { this.receptionistId = receptionistId; }
    public Integer getActualGuestCount() { return actualGuestCount; }
    public void setActualGuestCount(Integer actualGuestCount) { this.actualGuestCount = actualGuestCount; }
    public String getCheckinNo() { return checkinNo; }
    public void setCheckinNo(String checkinNo) { this.checkinNo = checkinNo; }
    public LocalDateTime getCheckinAt() { return checkinAt; }
    public void setCheckinAt(LocalDateTime checkinAt) { this.checkinAt = checkinAt; }
    public String getCheckinMethod() { return checkinMethod; }
    public void setCheckinMethod(String checkinMethod) { this.checkinMethod = checkinMethod; }
    public String getCheckinRemark() { return checkinRemark; }
    public void setCheckinRemark(String checkinRemark) { this.checkinRemark = checkinRemark; }
    public Integer getIdentityVerified() { return identityVerified; }
    public void setIdentityVerified(Integer identityVerified) { this.identityVerified = identityVerified; }
    public Long getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getCheckoutNo() { return checkoutNo; }
    public void setCheckoutNo(String checkoutNo) { this.checkoutNo = checkoutNo; }
    public LocalDateTime getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(LocalDateTime checkoutAt) { this.checkoutAt = checkoutAt; }
    public Long getCheckoutGateLocationId() { return checkoutGateLocationId; }
    public void setCheckoutGateLocationId(Long checkoutGateLocationId) { this.checkoutGateLocationId = checkoutGateLocationId; }
    public String getCheckoutMethod() { return checkoutMethod; }
    public void setCheckoutMethod(String checkoutMethod) { this.checkoutMethod = checkoutMethod; }
    public Integer getPassReturned() { return passReturned; }
    public void setPassReturned(Integer passReturned) { this.passReturned = passReturned; }
    public Integer getBelongingsChecked() { return belongingsChecked; }
    public void setBelongingsChecked(Integer belongingsChecked) { this.belongingsChecked = belongingsChecked; }
    public Integer getVehicleChecked() { return vehicleChecked; }
    public void setVehicleChecked(Integer vehicleChecked) { this.vehicleChecked = vehicleChecked; }
    public Integer getHostConfirmed() { return hostConfirmed; }
    public void setHostConfirmed(Integer hostConfirmed) { this.hostConfirmed = hostConfirmed; }
    public Long getCheckoutOperatorId() { return checkoutOperatorId; }
    public void setCheckoutOperatorId(Long checkoutOperatorId) { this.checkoutOperatorId = checkoutOperatorId; }
    public String getCheckoutResult() { return checkoutResult; }
    public void setCheckoutResult(String checkoutResult) { this.checkoutResult = checkoutResult; }
    public String getExceptionNote() { return exceptionNote; }
    public void setExceptionNote(String exceptionNote) { this.exceptionNote = exceptionNote; }
    public String getPassNo() { return passNo; }
    public void setPassNo(String passNo) { this.passNo = passNo; }
    public String getPassType() { return passType; }
    public void setPassType(String passType) { this.passType = passType; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public LocalDateTime getPassIssuedAt() { return passIssuedAt; }
    public void setPassIssuedAt(LocalDateTime passIssuedAt) { this.passIssuedAt = passIssuedAt; }
    public LocalDateTime getPassValidFrom() { return passValidFrom; }
    public void setPassValidFrom(LocalDateTime passValidFrom) { this.passValidFrom = passValidFrom; }
    public LocalDateTime getPassValidTo() { return passValidTo; }
    public void setPassValidTo(LocalDateTime passValidTo) { this.passValidTo = passValidTo; }
    public String getPassStatus() { return passStatus; }
    public void setPassStatus(String passStatus) { this.passStatus = passStatus; }
    public Long getPassIssuedBy() { return passIssuedBy; }
    public void setPassIssuedBy(Long passIssuedBy) { this.passIssuedBy = passIssuedBy; }
    public LocalDateTime getPassReturnedAt() { return passReturnedAt; }
    public void setPassReturnedAt(LocalDateTime passReturnedAt) { this.passReturnedAt = passReturnedAt; }
    public Long getPassReturnedBy() { return passReturnedBy; }
    public void setPassReturnedBy(Long passReturnedBy) { this.passReturnedBy = passReturnedBy; }
    public LocalDateTime getPassRevokedAt() { return passRevokedAt; }
    public void setPassRevokedAt(LocalDateTime passRevokedAt) { this.passRevokedAt = passRevokedAt; }
    public Long getPassRevokedBy() { return passRevokedBy; }
    public void setPassRevokedBy(Long passRevokedBy) { this.passRevokedBy = passRevokedBy; }
    public String getPassRevokeReason() { return passRevokeReason; }
    public void setPassRevokeReason(String passRevokeReason) { this.passRevokeReason = passRevokeReason; }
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
