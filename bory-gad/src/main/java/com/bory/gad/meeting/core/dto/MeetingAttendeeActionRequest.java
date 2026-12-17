package com.bory.gad.meeting.core.dto;

/** 参会人员动作请求（邀请等仅需说明的动作）。 */
public class MeetingAttendeeActionRequest {

    private String reason;

    /** 原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    private String remark;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
