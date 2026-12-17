package com.bory.gad.meeting.booking.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议申请（gad_meeting_application）。
 */
@TableName("gad_meeting_application")
public class MeetingApplication implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("application_no")
    private String applicationNo;

    @TableField("meeting_subject")
    private String meetingSubject;

    /** DAILY/MANAGEMENT/PROJECT/SPECIAL/TRAINING/OTHER */
    @TableField("meeting_type")
    private String meetingType;

    /** ONLINE/OFFLINE/HYBRID */
    @TableField("meeting_mode")
    private String meetingMode;

    @TableField("organizer_id")
    private Long organizerId;

    @TableField("organizer_dept_id")
    private Long organizerDeptId;

    @TableField("expected_start_at")
    private LocalDateTime expectedStartAt;

    @TableField("expected_end_at")
    private LocalDateTime expectedEndAt;

    @TableField("expected_attendee_count")
    private Integer expectedAttendeeCount;

    @TableField("meeting_purpose")
    private String meetingPurpose;

    @TableField("agenda")
    private String agenda;

    @TableField("online_platform")
    private String onlinePlatform;

    @TableField("online_meeting_url")
    private String onlineMeetingUrl;

    /** DRAFT/SUBMITTED/APPROVED/REJECTED/RETURNED/ARRANGED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    /** APPROVED/REJECTED/RETURNED */
    @TableField("review_result")
    private String reviewResult;

    @TableField("review_comment")
    private String reviewComment;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public String getMeetingSubject() { return meetingSubject; }
    public void setMeetingSubject(String meetingSubject) { this.meetingSubject = meetingSubject; }
    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }
    public String getMeetingMode() { return meetingMode; }
    public void setMeetingMode(String meetingMode) { this.meetingMode = meetingMode; }
    public Long getOrganizerId() { return organizerId; }
    public void setOrganizerId(Long organizerId) { this.organizerId = organizerId; }
    public Long getOrganizerDeptId() { return organizerDeptId; }
    public void setOrganizerDeptId(Long organizerDeptId) { this.organizerDeptId = organizerDeptId; }
    public LocalDateTime getExpectedStartAt() { return expectedStartAt; }
    public void setExpectedStartAt(LocalDateTime expectedStartAt) { this.expectedStartAt = expectedStartAt; }
    public LocalDateTime getExpectedEndAt() { return expectedEndAt; }
    public void setExpectedEndAt(LocalDateTime expectedEndAt) { this.expectedEndAt = expectedEndAt; }
    public Integer getExpectedAttendeeCount() { return expectedAttendeeCount; }
    public void setExpectedAttendeeCount(Integer expectedAttendeeCount) { this.expectedAttendeeCount = expectedAttendeeCount; }
    public String getMeetingPurpose() { return meetingPurpose; }
    public void setMeetingPurpose(String meetingPurpose) { this.meetingPurpose = meetingPurpose; }
    public String getAgenda() { return agenda; }
    public void setAgenda(String agenda) { this.agenda = agenda; }
    public String getOnlinePlatform() { return onlinePlatform; }
    public void setOnlinePlatform(String onlinePlatform) { this.onlinePlatform = onlinePlatform; }
    public String getOnlineMeetingUrl() { return onlineMeetingUrl; }
    public void setOnlineMeetingUrl(String onlineMeetingUrl) { this.onlineMeetingUrl = onlineMeetingUrl; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
