package com.bory.gad.meeting.minutes.dto;

import java.time.LocalDateTime;

/** 会议纪要新增/修订请求（gad_meeting_minutes）。每次修改生成新版本，不覆盖历史版本内容。 */
public class MeetingMinutesUpsertRequest {

    private Long companyId;

    /** 纪要编号由系统自动发号（GAD_MEETING_MINUTES），手工传入将被拒绝 */
    private String minutesNo;

    private Long meetingId;

    private String minutesTitle;

    /** 纪要正文（可空） */
    private String minutesContent;

    /** 记录人；为空时新增默认当前操作人、修订保留原记录人 */
    private Long recorderId;

    /** 记录时间；为空时新增默认当前时间、修订保留原记录时间 */
    private LocalDateTime recordedAt;

    /** 版本修改原因（可选；写入版本历史 change_reason，为空时使用默认说明） */
    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMinutesNo() { return minutesNo; }
    public void setMinutesNo(String minutesNo) { this.minutesNo = minutesNo; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getMinutesTitle() { return minutesTitle; }
    public void setMinutesTitle(String minutesTitle) { this.minutesTitle = minutesTitle; }
    public String getMinutesContent() { return minutesContent; }
    public void setMinutesContent(String minutesContent) { this.minutesContent = minutesContent; }
    public Long getRecorderId() { return recorderId; }
    public void setRecorderId(Long recorderId) { this.recorderId = recorderId; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
