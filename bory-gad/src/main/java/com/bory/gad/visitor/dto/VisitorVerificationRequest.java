package com.bory.gad.visitor.dto;

/** 现场身份核验建档请求。 */
public class VisitorVerificationRequest {

    private Long companyId;

    private Long appointmentId;

    private Long appointmentGuestId;

    private String docType;

    private String docNo;

    private String visitorName;

    private String unitName;

    private String visitorCategory;

    private String mobile;

    private String verifyChannel;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getAppointmentGuestId() { return appointmentGuestId; }
    public void setAppointmentGuestId(Long appointmentGuestId) { this.appointmentGuestId = appointmentGuestId; }
    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getVerifyChannel() { return verifyChannel; }
    public void setVerifyChannel(String verifyChannel) { this.verifyChannel = verifyChannel; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
