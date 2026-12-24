package com.bory.gad.visitor.dto;

/** 访客限制名单期限变更请求。 */
public class VisitorRestrictionExtendRequest {


    private Integer version;

    /** 新失效时间，必填 */
    private String newEffectiveTo;

    private String reason;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getNewEffectiveTo() { return newEffectiveTo; }
    public void setNewEffectiveTo(String newEffectiveTo) { this.newEffectiveTo = newEffectiveTo; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
