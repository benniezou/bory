package com.bory.gad.visitor.vo;

/**
 * 来访单人员明细出参。
 *
 * <p>子表仅存 visitorId，展示字段（姓名/掩码手机/单位/证件类型/档案编码/分类/状态）
 * 均由访客档案 gad_visitor 派生；旧字段名保留以兼容既有调用方。
 */
public class VisitorAppointmentGuestVO {

    private String id;

    private String appointmentId;

    private String visitorId;

    private Integer guestSequence;

    private String guestName;

    /** 掩码手机号 */
    private String mobile;

    /** 兼容字段：单位名称 */
    private String organizationName;

    private String identityType;

    private Boolean isPrimaryContact;

    private String checkStatus;

    private String remark;

    private String visitorCode;

    private String unitName;

    private String visitorCategory;

    private String mobileMasked;

    private String visitorStatus;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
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
    public Boolean getIsPrimaryContact() { return isPrimaryContact; }
    public void setIsPrimaryContact(Boolean isPrimaryContact) { this.isPrimaryContact = isPrimaryContact; }
    public String getCheckStatus() { return checkStatus; }
    public void setCheckStatus(String checkStatus) { this.checkStatus = checkStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getVisitorCode() { return visitorCode; }
    public void setVisitorCode(String visitorCode) { this.visitorCode = visitorCode; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
    public String getMobileMasked() { return mobileMasked; }
    public void setMobileMasked(String mobileMasked) { this.mobileMasked = mobileMasked; }
    public String getVisitorStatus() { return visitorStatus; }
    public void setVisitorStatus(String visitorStatus) { this.visitorStatus = visitorStatus; }
}
