package com.bory.gad.meeting.booking.dto;

/** 会议申请动作请求（显式安排/取消）。 */
public class MeetingApplicationActionRequest {

    /** 取消原因或安排备注（均非必填） */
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
