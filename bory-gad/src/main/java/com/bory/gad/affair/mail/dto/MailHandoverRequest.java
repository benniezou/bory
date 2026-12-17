package com.bory.gad.affair.mail.dto;

import java.time.LocalDateTime;

/** 邮件快递交接登记请求。 */
public class MailHandoverRequest {

    /** RECEIVE/TRANSFER/DELIVER/RETURN */
    private String handoverType;

    private Long fromPersonId;

    private String fromPersonName;

    private Long toPersonId;

    private String toPersonName;

    private LocalDateTime handoverAt;

    private Long handoverLocationId;

    private Long signatureFileRelationId;

    private String handoverRemark;

    public String getHandoverType() { return handoverType; }
    public void setHandoverType(String handoverType) { this.handoverType = handoverType; }
    public Long getFromPersonId() { return fromPersonId; }
    public void setFromPersonId(Long fromPersonId) { this.fromPersonId = fromPersonId; }
    public String getFromPersonName() { return fromPersonName; }
    public void setFromPersonName(String fromPersonName) { this.fromPersonName = fromPersonName; }
    public Long getToPersonId() { return toPersonId; }
    public void setToPersonId(Long toPersonId) { this.toPersonId = toPersonId; }
    public String getToPersonName() { return toPersonName; }
    public void setToPersonName(String toPersonName) { this.toPersonName = toPersonName; }
    public LocalDateTime getHandoverAt() { return handoverAt; }
    public void setHandoverAt(LocalDateTime handoverAt) { this.handoverAt = handoverAt; }
    public Long getHandoverLocationId() { return handoverLocationId; }
    public void setHandoverLocationId(Long handoverLocationId) { this.handoverLocationId = handoverLocationId; }
    public Long getSignatureFileRelationId() { return signatureFileRelationId; }
    public void setSignatureFileRelationId(Long signatureFileRelationId) { this.signatureFileRelationId = signatureFileRelationId; }
    public String getHandoverRemark() { return handoverRemark; }
    public void setHandoverRemark(String handoverRemark) { this.handoverRemark = handoverRemark; }
}
