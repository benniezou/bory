package com.bory.gad.visitor.dto;

/** 访客异常事件登记请求。 */
public class VisitorExceptionRequest {

    private Long companyId;

    private Long visitorId;

    private Long appointmentId;

    private Long checkinId;

    /** IDENTITY/ACCESS/PASS/BELONGING/VEHICLE/OVERTIME/SECURITY/OTHER */
    private String exceptionType;

    /** LOW/MEDIUM/HIGH/CRITICAL，空则默认 MEDIUM */
    private String severity;

    private String description;

    /** 发生时间，空则默认当前时间 */
    private String occurredAt;

    private Long assignedTo;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getOccurredAt() { return occurredAt; }
    public void setOccurredAt(String occurredAt) { this.occurredAt = occurredAt; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
