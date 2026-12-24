package com.bory.gad.visitor.vo;

/** 身份核验列表中的来访人员明细（手机号仅掩码）。 */
public class VisitorVerificationGuestVO {

    private String id;

    private String appointmentId;

    private String visitorId;

    private Integer guestSequence;

    private String guestName;

    private String mobileMasked;

    private String organizationName;

    private String identityType;

    private Boolean isPrimaryContact;

    private String checkStatus;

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
    public String getMobileMasked() { return mobileMasked; }
    public void setMobileMasked(String mobileMasked) { this.mobileMasked = mobileMasked; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String identityType) { this.identityType = identityType; }
    public Boolean getIsPrimaryContact() { return isPrimaryContact; }
    public void setIsPrimaryContact(Boolean isPrimaryContact) { this.isPrimaryContact = isPrimaryContact; }
    public String getCheckStatus() { return checkStatus; }
    public void setCheckStatus(String checkStatus) { this.checkStatus = checkStatus; }
}
