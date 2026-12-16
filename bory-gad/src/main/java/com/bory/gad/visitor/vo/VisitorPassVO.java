package com.bory.gad.visitor.vo;

import java.util.List;

/** 通行证出参（详情含地点授权与变更历史；列表不填充子列表）。 */
public class VisitorPassVO {

    private String id;

    private String companyId;

    private String passNo;

    private String passType;

    private String checkinId;

    private String visitorId;

    private String passCardNo;

    private String issueAt;

    private String validFrom;

    private String validTo;

    private String accessScope;

    private String accessTimeRule;

    private String passStatus;

    private String issuedBy;

    private String returnedAt;

    private String returnedBy;

    private String revokedAt;

    private String revokedBy;

    private String revokeReason;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<VisitorPassLocationVO> locations;

    private List<VisitorPassHistoryVO> history;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getPassNo() { return passNo; }
    public void setPassNo(String passNo) { this.passNo = passNo; }
    public String getPassType() { return passType; }
    public void setPassType(String passType) { this.passType = passType; }
    public String getCheckinId() { return checkinId; }
    public void setCheckinId(String checkinId) { this.checkinId = checkinId; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public String getIssueAt() { return issueAt; }
    public void setIssueAt(String issueAt) { this.issueAt = issueAt; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getAccessScope() { return accessScope; }
    public void setAccessScope(String accessScope) { this.accessScope = accessScope; }
    public String getAccessTimeRule() { return accessTimeRule; }
    public void setAccessTimeRule(String accessTimeRule) { this.accessTimeRule = accessTimeRule; }
    public String getPassStatus() { return passStatus; }
    public void setPassStatus(String passStatus) { this.passStatus = passStatus; }
    public String getIssuedBy() { return issuedBy; }
    public void setIssuedBy(String issuedBy) { this.issuedBy = issuedBy; }
    public String getReturnedAt() { return returnedAt; }
    public void setReturnedAt(String returnedAt) { this.returnedAt = returnedAt; }
    public String getReturnedBy() { return returnedBy; }
    public void setReturnedBy(String returnedBy) { this.returnedBy = returnedBy; }
    public String getRevokedAt() { return revokedAt; }
    public void setRevokedAt(String revokedAt) { this.revokedAt = revokedAt; }
    public String getRevokedBy() { return revokedBy; }
    public void setRevokedBy(String revokedBy) { this.revokedBy = revokedBy; }
    public String getRevokeReason() { return revokeReason; }
    public void setRevokeReason(String revokeReason) { this.revokeReason = revokeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<VisitorPassLocationVO> getLocations() { return locations; }
    public void setLocations(List<VisitorPassLocationVO> locations) { this.locations = locations; }
    public List<VisitorPassHistoryVO> getHistory() { return history; }
    public void setHistory(List<VisitorPassHistoryVO> history) { this.history = history; }
}
