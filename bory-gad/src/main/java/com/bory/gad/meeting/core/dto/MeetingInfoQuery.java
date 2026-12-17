package com.bory.gad.meeting.core.dto;

import java.time.LocalDateTime;

/** 正式会议列表查询条件（gad_meeting）。 */
public class MeetingInfoQuery {

    private Long companyId;

    /** DAILY/MANAGEMENT/PROJECT/SPECIAL/TRAINING/OTHER */
    private String meetingType;

    /** ONLINE/OFFLINE/HYBRID */
    private String meetingMode;

    /** PLANNED/READY/IN_PROGRESS/PAUSED/COMPLETED/POSTPONED/CANCELLED */
    private String status;

    private Long organizerId;

    private Long applicationId;

    private Long bookingId;

    private Long arrangementId;

    /** 计划开始时间范围（含下界） */
    private LocalDateTime plannedStartFrom;

    /** 计划开始时间范围（含上界） */
    private LocalDateTime plannedStartTo;

    /** 匹配会议编号/会议主题 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }
    public String getMeetingMode() { return meetingMode; }
    public void setMeetingMode(String meetingMode) { this.meetingMode = meetingMode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getOrganizerId() { return organizerId; }
    public void setOrganizerId(Long organizerId) { this.organizerId = organizerId; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
    public Long getArrangementId() { return arrangementId; }
    public void setArrangementId(Long arrangementId) { this.arrangementId = arrangementId; }
    public LocalDateTime getPlannedStartFrom() { return plannedStartFrom; }
    public void setPlannedStartFrom(LocalDateTime plannedStartFrom) { this.plannedStartFrom = plannedStartFrom; }
    public LocalDateTime getPlannedStartTo() { return plannedStartTo; }
    public void setPlannedStartTo(LocalDateTime plannedStartTo) { this.plannedStartTo = plannedStartTo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
