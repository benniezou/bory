package com.bory.gad.visitor.dto;

/** 访客限制名单期限变更请求。 */
public class VisitorRestrictionExtendRequest {

    private Long companyId;

    private Integer version;

    /** 新失效时间，必填 */
    private String newEffectiveTo;

    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getNewEffectiveTo() { return newEffectiveTo; }
    public void setNewEffectiveTo(String newEffectiveTo) { this.newEffectiveTo = newEffectiveTo; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
