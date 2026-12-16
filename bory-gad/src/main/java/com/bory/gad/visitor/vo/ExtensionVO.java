package com.bory.gad.visitor.vo;

/** 延期离厂出参（05.10）。 */
public class ExtensionVO {

    private String id;

    private String companyId;

    private String checkinId;

    private String originalLeaveAt;

    private String requestedLeaveAt;

    private String extensionReason;

    private String requestedBy;

    private String confirmedBy;

    private String confirmedAt;

    private String confirmResult;

    private String status;

    private String createdAt;

    private String updatedAt;

    private Integer version;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCheckinId() { return checkinId; }
    public void setCheckinId(String checkinId) { this.checkinId = checkinId; }
    public String getOriginalLeaveAt() { return originalLeaveAt; }
    public void setOriginalLeaveAt(String originalLeaveAt) { this.originalLeaveAt = originalLeaveAt; }
    public String getRequestedLeaveAt() { return requestedLeaveAt; }
    public void setRequestedLeaveAt(String requestedLeaveAt) { this.requestedLeaveAt = requestedLeaveAt; }
    public String getExtensionReason() { return extensionReason; }
    public void setExtensionReason(String extensionReason) { this.extensionReason = extensionReason; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getConfirmResult() { return confirmResult; }
    public void setConfirmResult(String confirmResult) { this.confirmResult = confirmResult; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
