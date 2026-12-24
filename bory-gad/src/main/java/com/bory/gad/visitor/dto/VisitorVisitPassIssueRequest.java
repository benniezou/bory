package com.bory.gad.visitor.dto;

/** 统一来访管理：通行证发放请求。 */
public class VisitorVisitPassIssueRequest {

    private Integer version;

    /** TEMPORARY / VIP / VEHICLE / CONTRACTOR / OTHER，缺省 TEMPORARY */
    private String passType;

    private String passCardNo;

    private String validFrom;

    private String validTo;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getPassType() { return passType; }
    public void setPassType(String passType) { this.passType = passType; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
}
