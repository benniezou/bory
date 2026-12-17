package com.bory.gad.meeting.minutes.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议纪要（gad_meeting_minutes）。
 *
 * <p>纪要编号由编号规则 GAD_MEETING_MINUTES（GAD-MM）生成，禁止手工录入；
 * 状态机：DRAFT →(confirm) CONFIRMED →(publish) PUBLISHED →(archive) ARCHIVED；
 * 每次编辑（含已发布修订）递增 version_no 并在 gad_meeting_minutes_version 追加全量快照，旧版本只读（05.7 #6）。
 */
@TableName("gad_meeting_minutes")
public class MeetingMinutes implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("minutes_no")
    private String minutesNo;

    @TableField("meeting_id")
    private Long meetingId;

    @TableField("minutes_title")
    private String minutesTitle;

    @TableField("minutes_content")
    private String minutesContent;

    @TableField("recorder_id")
    private Long recorderId;

    @TableField("recorded_at")
    private LocalDateTime recordedAt;

    @TableField("version_no")
    private Integer versionNo;

    /** DRAFT/CONFIRMED/PUBLISHED/ARCHIVED */
    @TableField("status")
    private String status;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("published_at")
    private LocalDateTime publishedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
