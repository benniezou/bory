package com.bory.gad.visitor.dto;

/** 通行证延期请求。 */
public class VisitorPassExtendRequest {

    private Long id;

    private Long companyId;

    private Integer version;

    private String newValidTo;

    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getNewValidTo() { return newValidTo; }
    public void setNewValidTo(String newValidTo) { this.newValidTo = newValidTo; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
