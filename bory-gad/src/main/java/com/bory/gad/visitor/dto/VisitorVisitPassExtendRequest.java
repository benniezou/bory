package com.bory.gad.visitor.dto;

/** 统一来访管理：通行证延期请求。 */
public class VisitorVisitPassExtendRequest {

    private Integer version;

    private String validTo;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
}
