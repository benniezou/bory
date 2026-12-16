package com.bory.gad.visitor.dto;

/** 延期离厂申请请求（05.10 延期申请）。 */
public class ExtensionRequest {

    private Long companyId;

    private Long checkinId;

    /** 申请延长至（必填，须晚于原预计离开时间） */
    private String requestedLeaveAt;

    /** 延期原因（必填，≤1000 字） */
    private String extensionReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getRequestedLeaveAt() { return requestedLeaveAt; }
    public void setRequestedLeaveAt(String requestedLeaveAt) { this.requestedLeaveAt = requestedLeaveAt; }
    public String getExtensionReason() { return extensionReason; }
    public void setExtensionReason(String extensionReason) { this.extensionReason = extensionReason; }
}
