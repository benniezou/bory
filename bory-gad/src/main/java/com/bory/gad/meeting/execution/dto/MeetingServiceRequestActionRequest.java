package com.bory.gad.meeting.execution.dto;

/** 会议服务申请动作请求（提交/确认/驳回/指派/处理/完成/取消）。 */
public class MeetingServiceRequestActionRequest {

    /** 原因（驳回/取消必填；其余动作作为审计说明可选） */
    private String reason;

    /** 原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    /** 执行责任人（assign 必填） */
    private Long assignedTo;

    /** 执行结果（complete 必填；也兼容 resultDescription 字段） */
    private String resultDescription;

    /** 执行结果别名 */
    private String executionResult;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getResultDescription() { return resultDescription; }
    public void setResultDescription(String resultDescription) { this.resultDescription = resultDescription; }
    public String getExecutionResult() { return executionResult; }
    public void setExecutionResult(String executionResult) { this.executionResult = executionResult; }
}
