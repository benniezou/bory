package com.bory.gad.visitor.vo;

/**
 * 访客证件记录出参（仅掩码；绝不出 docNoEnc / docNoHash）。
 */
public class VisitorIdentityVO {

    private String id;

    private String companyId;

    private String visitorId;

    private String docType;

    private String docNoMasked;

    private String verifyStatus;

    private String verifyAt;

    private String verifyChannel;

    private String verifiedBy;

    private String clearDueAt;

    private String clearedAt;

    private Boolean cleared;

    private Boolean isPrimary;

    private String remark;

    private Integer version;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public String getDocNoMasked() { return docNoMasked; }
    public void setDocNoMasked(String docNoMasked) { this.docNoMasked = docNoMasked; }
    public String getVerifyStatus() { return verifyStatus; }
    public void setVerifyStatus(String verifyStatus) { this.verifyStatus = verifyStatus; }
    public String getVerifyAt() { return verifyAt; }
    public void setVerifyAt(String verifyAt) { this.verifyAt = verifyAt; }
    public String getVerifyChannel() { return verifyChannel; }
    public void setVerifyChannel(String verifyChannel) { this.verifyChannel = verifyChannel; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public String getClearDueAt() { return clearDueAt; }
    public void setClearDueAt(String clearDueAt) { this.clearDueAt = clearDueAt; }
    public String getClearedAt() { return clearedAt; }
    public void setClearedAt(String clearedAt) { this.clearedAt = clearedAt; }
    public Boolean getCleared() { return cleared; }
    public void setCleared(Boolean cleared) { this.cleared = cleared; }
    public Boolean getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
