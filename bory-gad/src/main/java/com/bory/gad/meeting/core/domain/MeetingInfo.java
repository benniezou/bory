package com.bory.gad.meeting.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 正式会议主档（gad_meeting）。
 *
 * <p>会议编号由编号规则 GAD-MT（business_type=GAD_MEETING）生成，禁止手工录入；
 * data_version 在每次更新与状态流转时递增，用于 CAS 乐观锁控制。
 */
@TableName("gad_meeting")
public class MeetingInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("meeting_no")
    private String meetingNo;

    @TableField("application_id")
    private Long applicationId;

    @TableField("booking_id")
    private Long bookingId;

    @TableField("arrangement_id")
    private Long arrangementId;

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

    @TableField("host_employee_id")
    private Long hostEmployeeId;

    @TableField("secretary_employee_id")
    private Long secretaryEmployeeId;

    @TableField("planned_start_at")
    private LocalDateTime plannedStartAt;

    @TableField("planned_end_at")
    private LocalDateTime plannedEndAt;

    @TableField("actual_start_at")
    private LocalDateTime actualStartAt;

    @TableField("actual_end_at")
    private LocalDateTime actualEndAt;

    @TableField("online_platform")
    private String onlinePlatform;

    @TableField("online_meeting_url")
    private String onlineMeetingUrl;

    @TableField("meeting_password")
    private String meetingPassword;

    /** JSON 数组/对象文本（业务层校验合法 JSON） */
    @TableField("agenda")
    private String agenda;

    @TableField("attendee_count")
    private Integer attendeeCount;

    @TableField("actual_attendee_count")
    private Integer actualAttendeeCount;

    /** PLANNED/READY/IN_PROGRESS/PAUSED/COMPLETED/POSTPONED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("postpone_reason")
    private String postponeReason;

    @TableField("cancel_reason")
    private String cancelReason;

    @TableField("data_version")
    private Integer dataVersion;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
    public LocalDateTime getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(LocalDateTime actualEndAt) { this.actualEndAt = actualEndAt; }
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
    public Integer getActualAttendeeCount() { return actualAttendeeCount; }
    public void setActualAttendeeCount(Integer actualAttendeeCount) { this.actualAttendeeCount = actualAttendeeCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPostponeReason() { return postponeReason; }
    public void setPostponeReason(String postponeReason) { this.postponeReason = postponeReason; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public Integer getDataVersion() { return dataVersion; }
    public void setDataVersion(Integer dataVersion) { this.dataVersion = dataVersion; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
