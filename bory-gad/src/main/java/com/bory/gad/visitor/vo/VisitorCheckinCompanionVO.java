package com.bory.gad.visitor.vo;

/** 同行人员出参。 */
public class VisitorCheckinCompanionVO {

    private String id;

    private String checkinId;

    private String visitorId;

    private String companionName;

    private String mobile;

    private String identityType;

    private String checkinStatus;

    private String checkinAt;

    private String checkoutAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCheckinId() { return checkinId; }
    public void setCheckinId(String checkinId) { this.checkinId = checkinId; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getCompanionName() { return companionName; }
    public void setCompanionName(String companionName) { this.companionName = companionName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String identityType) { this.identityType = identityType; }
    public String getCheckinStatus() { return checkinStatus; }
    public void setCheckinStatus(String checkinStatus) { this.checkinStatus = checkinStatus; }
    public String getCheckinAt() { return checkinAt; }
    public void setCheckinAt(String checkinAt) { this.checkinAt = checkinAt; }
    public String getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(String checkoutAt) { this.checkoutAt = checkoutAt; }
}
