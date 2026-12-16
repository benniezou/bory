package com.bory.gad.visitor.dto;

/**
 * 来访单人员明细入参（团体来访）。
 */
public class VisitorAppointmentGuestInput {

    /** 访客序号（可空，按录入顺序 1..n 自动编号；重复序号拒绝） */
    private Integer guestSequence;

    private String guestName;

    private String mobile;

    private String organizationName;

    private Boolean isPrimaryContact;

    public Integer getGuestSequence() { return guestSequence; }
    public void setGuestSequence(Integer guestSequence) { this.guestSequence = guestSequence; }
    public String getGuestName() { return guestName; }
    public void setGuestName(String guestName) { this.guestName = guestName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public Boolean getIsPrimaryContact() { return isPrimaryContact; }
    public void setIsPrimaryContact(Boolean isPrimaryContact) { this.isPrimaryContact = isPrimaryContact; }
}
