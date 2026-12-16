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
 * 访客来访单人员明细（表 gad_visitor_appointment_guest）。
 *
 * <p>团体来访 = 一份来访单 + N 条人员明细；mobile 为低敏快照，不存证件号明文。
 * 该表无 created_by / updated_by 审计列（以 DDL 为准）。
 */
@TableName("gad_visitor_appointment_guest")
public class VisitorAppointmentGuest implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String CHECK_STATUS_PENDING = "PENDING";

    public static final String CHECK_STATUS_CHECKED = "CHECKED";

    public static final String CHECK_STATUS_REJECTED = "REJECTED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("appointment_id")
    private Long appointmentId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("guest_sequence")
    private Integer guestSequence;

    @TableField("guest_name")
    private String guestName;

    @TableField("mobile")
    private String mobile;

    @TableField("organization_name")
    private String organizationName;

    @TableField("identity_type")
    private String identityType;

    @TableField("identity_hash")
    private String identityHash;

    @TableField("is_primary_contact")
    private Integer isPrimaryContact;

    @TableField("check_status")
    private String checkStatus;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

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
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public Integer getGuestSequence() { return guestSequence; }
    public void setGuestSequence(Integer guestSequence) { this.guestSequence = guestSequence; }
    public String getGuestName() { return guestName; }
    public void setGuestName(String guestName) { this.guestName = guestName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String identityType) { this.identityType = identityType; }
    public String getIdentityHash() { return identityHash; }
    public void setIdentityHash(String identityHash) { this.identityHash = identityHash; }
    public Integer getIsPrimaryContact() { return isPrimaryContact; }
    public void setIsPrimaryContact(Integer isPrimaryContact) { this.isPrimaryContact = isPrimaryContact; }
    public String getCheckStatus() { return checkStatus; }
    public void setCheckStatus(String checkStatus) { this.checkStatus = checkStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
