package com.bory.gad.meeting.core.dto;

/** 会议通知记录新增请求（gad_meeting_notification），仅建档不执行真实发送。 */
public class MeetingNotificationCreateRequest {

    private Long companyId;

    private Long meetingId;

    /** 关联参会人员记录ID（可空；非空时必须属于该会议） */
    private Long attendeeId;

    /** EMPLOYEE/VISITOR/OTHER */
    private String recipientType;

    private Long recipientId;

    private String recipientName;

    /** INVITATION/CHANGE/CANCEL/REMINDER */
    private String notificationType;

    /** SYSTEM/EMAIL/SMS/OTHER */
    private String channel;

    /** 通知内容快照（可空） */
    private String contentSnapshot;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getAttendeeId() { return attendeeId; }
    public void setAttendeeId(Long attendeeId) { this.attendeeId = attendeeId; }
    public String getRecipientType() { return recipientType; }
    public void setRecipientType(String recipientType) { this.recipientType = recipientType; }
    public Long getRecipientId() { return recipientId; }
    public void setRecipientId(Long recipientId) { this.recipientId = recipientId; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getNotificationType() { return notificationType; }
    public void setNotificationType(String notificationType) { this.notificationType = notificationType; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getContentSnapshot() { return contentSnapshot; }
    public void setContentSnapshot(String contentSnapshot) { this.contentSnapshot = contentSnapshot; }
}
