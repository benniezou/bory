package com.bory.gad.visitor.dto;

import java.util.List;

/** 通行证发放请求。 */
public class VisitorPassIssueRequest {

    private Long companyId;

    private Long checkinId;

    private String passType;

    private String passCardNo;

    private String validFrom;

    private String validTo;

    private String accessScope;

    private String accessTimeRule;

    private List<VisitorPassLocationInput> locations;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getPassType() { return passType; }
    public void setPassType(String passType) { this.passType = passType; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getAccessScope() { return accessScope; }
    public void setAccessScope(String accessScope) { this.accessScope = accessScope; }
    public String getAccessTimeRule() { return accessTimeRule; }
    public void setAccessTimeRule(String accessTimeRule) { this.accessTimeRule = accessTimeRule; }
    public List<VisitorPassLocationInput> getLocations() { return locations; }
    public void setLocations(List<VisitorPassLocationInput> locations) { this.locations = locations; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
