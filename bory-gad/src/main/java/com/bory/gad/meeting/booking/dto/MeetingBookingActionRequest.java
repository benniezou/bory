package com.bory.gad.meeting.booking.dto;

/** 会议预约动作请求（取消/完成）。 */
public class MeetingBookingActionRequest {

    /** 取消原因（取消必填）/ 完成备注（可选） */
    private String reason;

    /** 取消原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
