package com.bory.gad.meeting.execution.vo;

/** 会议执行日志视图。 */
public class MeetingExecutionLogVO {

    private String id;

    private String companyId;

    private String meetingId;

    private String actionType;

    private String actionAt;

    private String beforeStatus;

    private String afterStatus;

    private String operatorId;

    private String reason;

    private String actualStartAt;

    private String actualEndAt;

    private Integer extensionMinutes;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getActionAt() { return actionAt; }
    public void setActionAt(String actionAt) { this.actionAt = actionAt; }
    public String getBeforeStatus() { return beforeStatus; }
    public void setBeforeStatus(String beforeStatus) { this.beforeStatus = beforeStatus; }
    public String getAfterStatus() { return afterStatus; }
    public void setAfterStatus(String afterStatus) { this.afterStatus = afterStatus; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(String actualStartAt) { this.actualStartAt = actualStartAt; }
    public String getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(String actualEndAt) { this.actualEndAt = actualEndAt; }
    public Integer getExtensionMinutes() { return extensionMinutes; }
    public void setExtensionMinutes(Integer extensionMinutes) { this.extensionMinutes = extensionMinutes; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
