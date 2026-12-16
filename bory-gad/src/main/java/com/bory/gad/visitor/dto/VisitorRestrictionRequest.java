package com.bory.gad.visitor.dto;

/** 访客限制名单新增请求（四要素：原因 / 期限 / 审批人 / 依据）。 */
public class VisitorRestrictionRequest {

    private Long companyId;

    private Long visitorId;

    /** DENY/REVIEW/RESTRICTED_ACCESS */
    private String restrictionType;

    /** SECURITY_VIOLATION/HARASSMENT/LEGAL_RECORD/OTHER，空则默认 OTHER */
    private String reasonCode;

    private String restrictionReason;

    /** 依据（附件引用 / 事件单号），必填 */
    private String evidenceRef;

    private Long sourceExceptionId;

    /** 生效时间，空则默认当前时间 */
    private String effectiveFrom;

    /** 失效时间，空则默认生效起 1 年 */
    private String effectiveTo;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getRestrictionType() { return restrictionType; }
    public void setRestrictionType(String restrictionType) { this.restrictionType = restrictionType; }
    public String getReasonCode() { return reasonCode; }
    public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }
    public String getRestrictionReason() { return restrictionReason; }
    public void setRestrictionReason(String restrictionReason) { this.restrictionReason = restrictionReason; }
    public String getEvidenceRef() { return evidenceRef; }
    public void setEvidenceRef(String evidenceRef) { this.evidenceRef = evidenceRef; }
    public Long getSourceExceptionId() { return sourceExceptionId; }
    public void setSourceExceptionId(Long sourceExceptionId) { this.sourceExceptionId = sourceExceptionId; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
}
