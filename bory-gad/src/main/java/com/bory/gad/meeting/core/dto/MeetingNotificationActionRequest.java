package com.bory.gad.meeting.core.dto;

/** 会议通知状态动作请求（标记已发送/标记失败/取消）。 */
public class MeetingNotificationActionRequest {

    /** 失败原因（标记失败必填） */
    private String failureReason;

    private String reason;

    /** 原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    private String remark;

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
