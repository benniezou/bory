package com.bory.gad.meeting.minutes.vo;

/** 会议纪要视图对象（gad_meeting_minutes）。 */
public class MeetingMinutesVO {

    private String id;

    private String companyId;

    private String minutesNo;

    private String meetingId;

    private String minutesTitle;

    private String minutesContent;

    private String recorderId;

    private String recordedAt;

    private Integer versionNo;

    private String status;

    private String confirmedBy;

    private String confirmedAt;

    private String publishedAt;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getMinutesNo() { return minutesNo; }
    public void setMinutesNo(String minutesNo) { this.minutesNo = minutesNo; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getMinutesTitle() { return minutesTitle; }
    public void setMinutesTitle(String minutesTitle) { this.minutesTitle = minutesTitle; }
    public String getMinutesContent() { return minutesContent; }
    public void setMinutesContent(String minutesContent) { this.minutesContent = minutesContent; }
    public String getRecorderId() { return recorderId; }
    public void setRecorderId(String recorderId) { this.recorderId = recorderId; }
    public String getRecordedAt() { return recordedAt; }
    public void setRecordedAt(String recordedAt) { this.recordedAt = recordedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getPublishedAt() { return publishedAt; }
    public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
