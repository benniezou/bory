package com.bory.gad.meeting.core.dto;

/** 参会人员邀请响应请求（接受/拒绝/取消邀请）。 */
public class MeetingAttendeeRespondRequest {

    /** 响应：ACCEPT/DECLINE/CANCEL（兼容直接传 ACCEPTED/DECLINED/CANCELLED） */
    private String response;

    /** 响应别名：ACCEPTED/DECLINED/CANCELLED */
    private String invitationStatus;

    private String reason;

    /** 原因别名（兼容前端 changeReason 字段） */
    private String changeReason;

    private String remark;

    public String getResponse() { return response; }
    public void setResponse(String response) { this.response = response; }
    public String getInvitationStatus() { return invitationStatus; }
    public void setInvitationStatus(String invitationStatus) { this.invitationStatus = invitationStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
