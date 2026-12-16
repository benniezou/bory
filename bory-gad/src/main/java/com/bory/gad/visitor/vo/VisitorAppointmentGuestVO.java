package com.bory.gad.visitor.vo;

/**
 * 来访单人员明细出参（mobile 为低敏快照原值）。
 */
public class VisitorAppointmentGuestVO {

    private String id;

    private String appointmentId;

    private String visitorId;

    private Integer guestSequence;

    private String guestName;

    private String mobile;

    private String organizationName;

    private String identityType;

    private Boolean isPrimaryContact;

    private String checkStatus;

    private String remark;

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
}
