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
 * 访客到访登记（表 gad_visitor_checkin，05.6 入访登记）。
 */
@TableName("gad_visitor_checkin")
public class VisitorCheckin implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_CHECKED_IN = "CHECKED_IN";

    public static final String STATUS_IN_SITE = "IN_SITE";

    public static final String STATUS_CHECKED_OUT = "CHECKED_OUT";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_ABNORMAL = "ABNORMAL";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_CHECKIN";

    public static final String METHOD_MANUAL = "MANUAL";

    public static final String METHOD_QR = "QR";

    public static final String METHOD_CARD = "CARD";

    public static final String METHOD_DEVICE = "DEVICE";

    public static final String METHOD_OTHER = "OTHER";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("checkin_no")
    private String checkinNo;

    @TableField("appointment_id")
    private Long appointmentId;

    @TableField("appointment_guest_id")
    private Long appointmentGuestId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("visitor_name")
    private String visitorName;

    @TableField("visitor_mobile")
    private String visitorMobile;

    @TableField("organization_name")
    private String organizationName;

    @TableField("identity_type")
    private String identityType;

    @TableField("identity_hash")
    private String identityHash;

    @TableField("host_employee_id")
    private Long hostEmployeeId;

    @TableField("host_dept_id")
    private Long hostDeptId;

    @TableField("visit_location_id")
    private Long visitLocationId;

    @TableField("entry_gate_location_id")
    private Long entryGateLocationId;

    @TableField("checkin_at")
    private LocalDateTime checkinAt;

    @TableField("checkin_method")
    private String checkinMethod;

    @TableField("identity_verified")
    private Integer identityVerified;

    @TableField("verified_by")
    private Long verifiedBy;

    @TableField("verified_at")
    private LocalDateTime verifiedAt;

    @TableField("visit_reason")
    private String visitReason;

    @TableField("actual_guest_count")
    private Integer actualGuestCount;

    @TableField("expected_leave_at")
    private LocalDateTime expectedLeaveAt;

    @TableField("status")
    private String status;

    @TableField("receptionist_id")
    private Long receptionistId;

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
    public String getCheckinNo() { return checkinNo; }
    public void setCheckinNo(String checkinNo) { this.checkinNo = checkinNo; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getAppointmentGuestId() { return appointmentGuestId; }
    public void setAppointmentGuestId(Long appointmentGuestId) { this.appointmentGuestId = appointmentGuestId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorMobile() { return visitorMobile; }
    public void setVisitorMobile(String visitorMobile) { this.visitorMobile = visitorMobile; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String identityType) { this.identityType = identityType; }
    public String getIdentityHash() { return identityHash; }
    public void setIdentityHash(String identityHash) { this.identityHash = identityHash; }
    public Long getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(Long hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public Long getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(Long hostDeptId) { this.hostDeptId = hostDeptId; }
    public Long getVisitLocationId() { return visitLocationId; }
    public void setVisitLocationId(Long visitLocationId) { this.visitLocationId = visitLocationId; }
    public Long getEntryGateLocationId() { return entryGateLocationId; }
    public void setEntryGateLocationId(Long entryGateLocationId) { this.entryGateLocationId = entryGateLocationId; }
    public LocalDateTime getCheckinAt() { return checkinAt; }
    public void setCheckinAt(LocalDateTime checkinAt) { this.checkinAt = checkinAt; }
    public String getCheckinMethod() { return checkinMethod; }
    public void setCheckinMethod(String checkinMethod) { this.checkinMethod = checkinMethod; }
    public Integer getIdentityVerified() { return identityVerified; }
    public void setIdentityVerified(Integer identityVerified) { this.identityVerified = identityVerified; }
    public Long getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public Integer getActualGuestCount() { return actualGuestCount; }
    public void setActualGuestCount(Integer actualGuestCount) { this.actualGuestCount = actualGuestCount; }
    public LocalDateTime getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(LocalDateTime expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getReceptionistId() { return receptionistId; }
    public void setReceptionistId(Long receptionistId) { this.receptionistId = receptionistId; }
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
