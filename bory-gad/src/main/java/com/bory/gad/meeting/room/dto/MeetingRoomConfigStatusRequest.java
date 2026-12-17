package com.bory.gad.meeting.room.dto;

/** 会议室配置类子表（分类/布局/办公资源）状态切换请求：ACTIVE/DISABLED。 */
public class MeetingRoomConfigStatusRequest {

    private String status;

    private String targetStatus;

    private String reason;

    private String changeReason;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
