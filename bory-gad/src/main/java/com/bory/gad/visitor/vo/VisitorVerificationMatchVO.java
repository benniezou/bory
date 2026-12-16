package com.bory.gad.visitor.vo;

/** 身份核验匹配结果（证件号/手机号均掩码输出）。 */
public class VisitorVerificationMatchVO {

    private Boolean matched;

    private String visitorId;

    private String visitorCode;

    private String visitorName;

    private String unitName;

    private String visitorCategory;

    private String visitorStatus;

    private String maskedDocNo;

    private String maskedMobile;

    private Boolean restricted;

    public Boolean getMatched() { return matched; }
    public void setMatched(Boolean matched) { this.matched = matched; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getVisitorCode() { return visitorCode; }
    public void setVisitorCode(String visitorCode) { this.visitorCode = visitorCode; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
    public String getVisitorStatus() { return visitorStatus; }
    public void setVisitorStatus(String visitorStatus) { this.visitorStatus = visitorStatus; }
    public String getMaskedDocNo() { return maskedDocNo; }
    public void setMaskedDocNo(String maskedDocNo) { this.maskedDocNo = maskedDocNo; }
    public String getMaskedMobile() { return maskedMobile; }
    public void setMaskedMobile(String maskedMobile) { this.maskedMobile = maskedMobile; }
    public Boolean getRestricted() { return restricted; }
    public void setRestricted(Boolean restricted) { this.restricted = restricted; }
}
