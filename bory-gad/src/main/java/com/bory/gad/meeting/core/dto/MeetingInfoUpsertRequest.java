package com.bory.gad.meeting.core.dto;

import java.time.LocalDateTime;

/**
 * 正式会议新增/修改请求（gad_meeting）。
 *
 * <p>meeting_no 由编号规则 GAD-MT 自动生成，手工传入将被拒绝；
 * 更新时 dataVersion 必填（CAS 乐观锁）。
 */
public class MeetingInfoUpsertRequest {

    private Long companyId;

    /** 会议编号由系统发号，手工传入将被拒绝 */
    private String meetingNo;

    /** 来源会议申请ID（可空，必须与来源安排一致） */
    private Long applicationId;

    /** 来源会议预约ID（可空，必须与来源安排一致） */
    private Long bookingId;

    /** 来源会议安排ID（可空；非空时必须为已确认 CONFIRMED 且同公司的安排） */
    private Long arrangementId;

    private String meetingSubject;

    /** DAILY/MANAGEMENT/PROJECT/SPECIAL/TRAINING/OTHER */
    private String meetingType;

    /** ONLINE/OFFLINE/HYBRID */
    private String meetingMode;

    private Long organizerId;

    private Long organizerDeptId;

    private Long hostEmployeeId;

    private Long secretaryEmployeeId;

    private LocalDateTime plannedStartAt;

    private LocalDateTime plannedEndAt;

    private String onlinePlatform;

    private String onlineMeetingUrl;

    private String meetingPassword;

    /** 会议议程：必须为合法 JSON 文本（数组或对象） */
    private String agenda;

    private Integer attendeeCount;

    private String remark;

    /** 业务版本（更新时必填，必须等于当前记录 data_version） */
    private Integer dataVersion;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMeetingNo() { return meetingNo; }
    public void setMeetingNo(String meetingNo) { this.meetingNo = meetingNo; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
    public Long getArrangementId() { return arrangementId; }
    public void setArrangementId(Long arrangementId) { this.arrangementId = arrangementId; }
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
    public Long getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(Long hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public Long getSecretaryEmployeeId() { return secretaryEmployeeId; }
    public void setSecretaryEmployeeId(Long secretaryEmployeeId) { this.secretaryEmployeeId = secretaryEmployeeId; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(LocalDateTime plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public String getOnlinePlatform() { return onlinePlatform; }
    public void setOnlinePlatform(String onlinePlatform) { this.onlinePlatform = onlinePlatform; }
    public String getOnlineMeetingUrl() { return onlineMeetingUrl; }
    public void setOnlineMeetingUrl(String onlineMeetingUrl) { this.onlineMeetingUrl = onlineMeetingUrl; }
    public String getMeetingPassword() { return meetingPassword; }
    public void setMeetingPassword(String meetingPassword) { this.meetingPassword = meetingPassword; }
    public String getAgenda() { return agenda; }
    public void setAgenda(String agenda) { this.agenda = agenda; }
    public Integer getAttendeeCount() { return attendeeCount; }
    public void setAttendeeCount(Integer attendeeCount) { this.attendeeCount = attendeeCount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getDataVersion() { return dataVersion; }
    public void setDataVersion(Integer dataVersion) { this.dataVersion = dataVersion; }
}
