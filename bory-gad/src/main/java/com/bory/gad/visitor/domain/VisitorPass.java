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
 * 访客通行证（表 gad_visitor_pass，05.7 通行）。
 */
@TableName("gad_visitor_pass")
public class VisitorPass implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_ACTIVE = "ACTIVE";

    public static final String STATUS_RETURNED = "RETURNED";

    public static final String STATUS_EXPIRED = "EXPIRED";

    public static final String STATUS_LOST = "LOST";

    public static final String STATUS_REVOKED = "REVOKED";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_PASS";

    public static final String TYPE_TEMPORARY = "TEMPORARY";

    public static final String TYPE_VIP = "VIP";

    public static final String TYPE_VEHICLE = "VEHICLE";

    public static final String TYPE_CONTRACTOR = "CONTRACTOR";

    public static final String TYPE_OTHER = "OTHER";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("pass_no")
    private String passNo;

    @TableField("pass_type")
    private String passType;

    @TableField("checkin_id")
    private Long checkinId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("pass_card_no")
    private String passCardNo;

    @TableField("issue_at")
    private LocalDateTime issueAt;

    @TableField("valid_from")
    private LocalDateTime validFrom;

    @TableField("valid_to")
    private LocalDateTime validTo;

    @TableField("access_scope")
    private String accessScope;

    @TableField("access_time_rule")
    private String accessTimeRule;

    @TableField("pass_status")
    private String passStatus;

    @TableField("issued_by")
    private Long issuedBy;

    @TableField("returned_at")
    private LocalDateTime returnedAt;

    @TableField("returned_by")
    private Long returnedBy;

    @TableField("revoked_at")
    private LocalDateTime revokedAt;

    @TableField("revoked_by")
    private Long revokedBy;

    @TableField("revoke_reason")
    private String revokeReason;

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
    public String getPassNo() { return passNo; }
    public void setPassNo(String passNo) { this.passNo = passNo; }
    public String getPassType() { return passType; }
    public void setPassType(String passType) { this.passType = passType; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public LocalDateTime getIssueAt() { return issueAt; }
    public void setIssueAt(LocalDateTime issueAt) { this.issueAt = issueAt; }
    public LocalDateTime getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDateTime validFrom) { this.validFrom = validFrom; }
    public LocalDateTime getValidTo() { return validTo; }
    public void setValidTo(LocalDateTime validTo) { this.validTo = validTo; }
    public String getAccessScope() { return accessScope; }
    public void setAccessScope(String accessScope) { this.accessScope = accessScope; }
    public String getAccessTimeRule() { return accessTimeRule; }
    public void setAccessTimeRule(String accessTimeRule) { this.accessTimeRule = accessTimeRule; }
    public String getPassStatus() { return passStatus; }
    public void setPassStatus(String passStatus) { this.passStatus = passStatus; }
    public Long getIssuedBy() { return issuedBy; }
    public void setIssuedBy(Long issuedBy) { this.issuedBy = issuedBy; }
    public LocalDateTime getReturnedAt() { return returnedAt; }
    public void setReturnedAt(LocalDateTime returnedAt) { this.returnedAt = returnedAt; }
    public Long getReturnedBy() { return returnedBy; }
    public void setReturnedBy(Long returnedBy) { this.returnedBy = returnedBy; }
    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime revokedAt) { this.revokedAt = revokedAt; }
    public Long getRevokedBy() { return revokedBy; }
    public void setRevokedBy(Long revokedBy) { this.revokedBy = revokedBy; }
    public String getRevokeReason() { return revokeReason; }
    public void setRevokeReason(String revokeReason) { this.revokeReason = revokeReason; }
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
