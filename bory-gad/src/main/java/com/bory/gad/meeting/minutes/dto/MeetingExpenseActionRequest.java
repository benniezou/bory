package com.bory.gad.meeting.minutes.dto;

/** 会议费用动作请求（确认/驳回/取消）。 */
public class MeetingExpenseActionRequest {

    /** 说明/原因（驳回、取消必填；确认可选） */
    private String reason;

    /** 原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
