package com.bory.gad.meeting.core.dto;

/** 会议通知列表查询条件（gad_meeting_notification）。 */
public class MeetingNotificationQuery {

    private Long companyId;

    private Long meetingId;

    /** EMPLOYEE/VISITOR/OTHER */
    private String recipientType;

    /** INVITATION/CHANGE/CANCEL/REMINDER */
    private String notificationType;

    /** SYSTEM/EMAIL/SMS/OTHER */
    private String channel;

    /** PENDING/SENT/FAILED/CANCELLED */
    private String sendStatus;

    /** 匹配接收人姓名/通知内容 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getRecipientType() { return recipientType; }
    public void setRecipientType(String recipientType) { this.recipientType = recipientType; }
    public String getNotificationType() { return notificationType; }
    public void setNotificationType(String notificationType) { this.notificationType = notificationType; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getSendStatus() { return sendStatus; }
    public void setSendStatus(String sendStatus) { this.sendStatus = sendStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
