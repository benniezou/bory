package com.bory.gad.meeting.minutes.dto;

import java.time.LocalDate;

/** 会议决议新增/编辑请求（gad_meeting_resolution）。 */
public class MeetingResolutionUpsertRequest {

    private Long companyId;

    /** 决议编号由系统自动发号（GAD_MEETING_RESOLUTION），手工传入将被拒绝 */
    private String resolutionNo;

    private Long meetingId;

    /** 来源纪要ID（可空；非空时须属于同一正式会议） */
    private Long minutesId;

    private String resolutionTitle;

    private String resolutionContent;

    /** 责任员工 HRM ID */
    private Long responsibleEmployeeId;

    private Long responsibleDeptId;

    /** 计划开始日期（与要求完成日期同时存在时不得晚于要求完成日期） */
    private LocalDate plannedStartDate;

    private LocalDate dueDate;

    /** LOW/NORMAL/HIGH/URGENT（为空默认 NORMAL） */
    private String priority;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getResolutionNo() { return resolutionNo; }
    public void setResolutionNo(String resolutionNo) { this.resolutionNo = resolutionNo; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getMinutesId() { return minutesId; }
    public void setMinutesId(Long minutesId) { this.minutesId = minutesId; }
    public String getResolutionTitle() { return resolutionTitle; }
    public void setResolutionTitle(String resolutionTitle) { this.resolutionTitle = resolutionTitle; }
    public String getResolutionContent() { return resolutionContent; }
    public void setResolutionContent(String resolutionContent) { this.resolutionContent = resolutionContent; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public Long getResponsibleDeptId() { return responsibleDeptId; }
    public void setResponsibleDeptId(Long responsibleDeptId) { this.responsibleDeptId = responsibleDeptId; }
    public LocalDate getPlannedStartDate() { return plannedStartDate; }
    public void setPlannedStartDate(LocalDate plannedStartDate) { this.plannedStartDate = plannedStartDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
}
