package com.bory.gad.meeting.execution.dto;

import java.time.LocalDateTime;

/** 会议执行动作请求（开始/暂停/恢复/结束/延期/取消/延长/异常/通用日志登记）。 */
public class MeetingExecutionActionRequest {

    private Long companyId;

    /** 通用日志登记（record）时必填；其余动作由接口路径确定并忽略该字段 */
    private String actionType;

    /** 操作时间；为空时默认当前时间 */
    private LocalDateTime actionAt;

    /** 原因/说明（POSTPONE/CANCEL/EXCEPTION/record 必填） */
    private String reason;

    /** 实际开始时间（START 可选；为空时取 actionAt） */
    private LocalDateTime actualStartAt;

    /** 实际结束时间（END 可选；为空时取 actionAt） */
    private LocalDateTime actualEndAt;

    /** 延长分钟数（EXTEND 必填且 > 0） */
    private Integer extensionMinutes;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public LocalDateTime getActionAt() { return actionAt; }
    public void setActionAt(LocalDateTime actionAt) { this.actionAt = actionAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
    public LocalDateTime getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(LocalDateTime actualEndAt) { this.actualEndAt = actualEndAt; }
    public Integer getExtensionMinutes() { return extensionMinutes; }
    public void setExtensionMinutes(Integer extensionMinutes) { this.extensionMinutes = extensionMinutes; }
}
