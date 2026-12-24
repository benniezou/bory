package com.bory.gad.visitor.dto;

/** 同行人员录入项。 */
public class VisitorCheckinCompanionInput {

    private Long visitorId;

    private String companionName;

    private String mobile;

    private String identityType;

    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getCompanionName() { return companionName; }
    public void setCompanionName(String companionName) { this.companionName = companionName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String identityType) { this.identityType = identityType; }
}
