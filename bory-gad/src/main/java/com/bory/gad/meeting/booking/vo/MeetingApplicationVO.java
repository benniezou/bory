package com.bory.gad.meeting.booking.vo;

import java.util.List;

/** 会议申请视图。 */
public class MeetingApplicationVO {

    private String id;

    private String companyId;

    private String applicationNo;

    private String meetingSubject;

    private String meetingType;

    private String meetingMode;

    private String organizerId;

    private String organizerDeptId;

    private String expectedStartAt;

    private String expectedEndAt;

    private Integer expectedAttendeeCount;

    private String meetingPurpose;

    private String agenda;

    private String onlinePlatform;

    private String onlineMeetingUrl;

    private String status;

    private String submittedAt;

    private String reviewerId;

    private String reviewedAt;

    private String reviewResult;

    private String reviewComment;

    private String createdAt;

    private String updatedAt;

    /** 会议室需求（仅详情返回） */
    private List<MeetingApplicationRoomVO> rooms;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public String getMeetingSubject() { return meetingSubject; }
    public void setMeetingSubject(String meetingSubject) { this.meetingSubject = meetingSubject; }
    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }
    public String getMeetingMode() { return meetingMode; }
    public void setMeetingMode(String meetingMode) { this.meetingMode = meetingMode; }
    public String getOrganizerId() { return organizerId; }
    public void setOrganizerId(String organizerId) { this.organizerId = organizerId; }
    public String getOrganizerDeptId() { return organizerDeptId; }
    public void setOrganizerDeptId(String organizerDeptId) { this.organizerDeptId = organizerDeptId; }
    public String getExpectedStartAt() { return expectedStartAt; }
    public void setExpectedStartAt(String expectedStartAt) { this.expectedStartAt = expectedStartAt; }
    public String getExpectedEndAt() { return expectedEndAt; }
    public void setExpectedEndAt(String expectedEndAt) { this.expectedEndAt = expectedEndAt; }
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
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<MeetingApplicationRoomVO> getRooms() { return rooms; }
    public void setRooms(List<MeetingApplicationRoomVO> rooms) { this.rooms = rooms; }
}
