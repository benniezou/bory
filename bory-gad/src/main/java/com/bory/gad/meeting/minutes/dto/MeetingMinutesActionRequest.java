package com.bory.gad.meeting.minutes.dto;

/** 会议纪要动作请求（确认/发布/归档）。 */
public class MeetingMinutesActionRequest {

    /** 说明（可选，写入状态审计日志） */
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
