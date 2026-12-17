package com.bory.gad.affair.mail.vo;

/** 邮件快递交接记录视图。 */
public class MailHandoverVO {

    private String id;

    private String companyId;

    private String mailId;

    private String handoverType;

    private String fromPersonId;

    private String fromPersonName;

    private String toPersonId;

    private String toPersonName;

    private String handoverAt;

    private String handoverLocationId;

    private String signatureFileRelationId;

    private String handoverRemark;

    private String recordedBy;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getMailId() { return mailId; }
    public void setMailId(String mailId) { this.mailId = mailId; }
    public String getHandoverType() { return handoverType; }
    public void setHandoverType(String handoverType) { this.handoverType = handoverType; }
    public String getFromPersonId() { return fromPersonId; }
    public void setFromPersonId(String fromPersonId) { this.fromPersonId = fromPersonId; }
    public String getFromPersonName() { return fromPersonName; }
    public void setFromPersonName(String fromPersonName) { this.fromPersonName = fromPersonName; }
    public String getToPersonId() { return toPersonId; }
    public void setToPersonId(String toPersonId) { this.toPersonId = toPersonId; }
    public String getToPersonName() { return toPersonName; }
    public void setToPersonName(String toPersonName) { this.toPersonName = toPersonName; }
    public String getHandoverAt() { return handoverAt; }
    public void setHandoverAt(String handoverAt) { this.handoverAt = handoverAt; }
    public String getHandoverLocationId() { return handoverLocationId; }
    public void setHandoverLocationId(String handoverLocationId) { this.handoverLocationId = handoverLocationId; }
    public String getSignatureFileRelationId() { return signatureFileRelationId; }
    public void setSignatureFileRelationId(String signatureFileRelationId) { this.signatureFileRelationId = signatureFileRelationId; }
    public String getHandoverRemark() { return handoverRemark; }
    public void setHandoverRemark(String handoverRemark) { this.handoverRemark = handoverRemark; }
    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
