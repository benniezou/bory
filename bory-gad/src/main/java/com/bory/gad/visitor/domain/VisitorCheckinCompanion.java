package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客同行人员（表 gad_visitor_checkin_companion，仅 created_at 审计列）。
 */
@TableName("gad_visitor_checkin_companion")
public class VisitorCheckinCompanion implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String CHECKIN_STATUS_CHECKED_IN = "CHECKED_IN";

    public static final String CHECKIN_STATUS_CHECKED_OUT = "CHECKED_OUT";

    public static final String CHECKIN_STATUS_REJECTED = "REJECTED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("checkin_id")
    private Long checkinId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("companion_name")
    private String companionName;

    @TableField("mobile")
    private String mobile;

    @TableField("identity_type")
    private String identityType;

    @TableField("identity_hash")
    private String identityHash;

    @TableField("checkin_status")
    private String checkinStatus;

    @TableField("checkin_at")
    private LocalDateTime checkinAt;

    @TableField("checkout_at")
    private LocalDateTime checkoutAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getCompanionName() { return companionName; }
    public void setCompanionName(String companionName) { this.companionName = companionName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String identityType) { this.identityType = identityType; }
    public String getIdentityHash() { return identityHash; }
    public void setIdentityHash(String identityHash) { this.identityHash = identityHash; }
    public String getCheckinStatus() { return checkinStatus; }
    public void setCheckinStatus(String checkinStatus) { this.checkinStatus = checkinStatus; }
    public LocalDateTime getCheckinAt() { return checkinAt; }
    public void setCheckinAt(LocalDateTime checkinAt) { this.checkinAt = checkinAt; }
    public LocalDateTime getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(LocalDateTime checkoutAt) { this.checkoutAt = checkoutAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
