package com.bory.gad.meeting.core.dto;

import java.time.LocalDateTime;

/** 参会人员签到/签退/请假/缺席请求。 */
public class MeetingAttendeeAttendanceRequest {

    /** CHECK_IN/LATE/CHECK_OUT/LEAVE/ABSENT */
    private String action;

    /** 签到时间（CHECK_IN/LATE 可选，默认当前时间） */
    private LocalDateTime checkInAt;

    /** 签退时间（CHECK_OUT 可选，默认当前时间） */
    private LocalDateTime checkOutAt;

    private String reason;

    /** 原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    private String remark;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public LocalDateTime getCheckInAt() { return checkInAt; }
    public void setCheckInAt(LocalDateTime checkInAt) { this.checkInAt = checkInAt; }
    public LocalDateTime getCheckOutAt() { return checkOutAt; }
    public void setCheckOutAt(LocalDateTime checkOutAt) { this.checkOutAt = checkOutAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
