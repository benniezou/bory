package com.bory.gad.meeting.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议参会人员（gad_meeting_attendee）。
 *
 * <p>attendee_name/dept_id/mobile/email 均为建档时快照，不随主档修改被覆盖；
 * INTERNAL 必须关联 employee_id，EXTERNAL 可选关联 GAD-05 visitor_id。
 */
@TableName("gad_meeting_attendee")
public class MeetingAttendee implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("meeting_id")
    private Long meetingId;

    /** INTERNAL/EXTERNAL */
    @TableField("attendee_type")
    private String attendeeType;

    @TableField("employee_id")
    private Long employeeId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("attendee_name")
    private String attendeeName;

    @TableField("dept_id")
    private Long deptId;

    @TableField("mobile")
    private String mobile;

    @TableField("email")
    private String email;

    /** HOST/CHAIRMAN/ATTENDEE/OBSERVER/RECORDER */
    @TableField("attendee_role")
    private String attendeeRole;

    /** 是否必须参会：0/1 */
    @TableField("is_required")
    private Integer isRequired;

    /** PENDING/INVITED/ACCEPTED/DECLINED/CANCELLED */
    @TableField("invitation_status")
    private String invitationStatus;

    /** NOT_CHECKED/PRESENT/LATE/ABSENT/LEAVE */
    @TableField("attendance_status")
    private String attendanceStatus;

    @TableField("check_in_at")
    private LocalDateTime checkInAt;

    @TableField("check_out_at")
    private LocalDateTime checkOutAt;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getAttendeeType() { return attendeeType; }
    public void setAttendeeType(String attendeeType) { this.attendeeType = attendeeType; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getAttendeeName() { return attendeeName; }
    public void setAttendeeName(String attendeeName) { this.attendeeName = attendeeName; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getAttendeeRole() { return attendeeRole; }
    public void setAttendeeRole(String attendeeRole) { this.attendeeRole = attendeeRole; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public String getInvitationStatus() { return invitationStatus; }
    public void setInvitationStatus(String invitationStatus) { this.invitationStatus = invitationStatus; }
    public String getAttendanceStatus() { return attendanceStatus; }
    public void setAttendanceStatus(String attendanceStatus) { this.attendanceStatus = attendanceStatus; }
    public LocalDateTime getCheckInAt() { return checkInAt; }
    public void setCheckInAt(LocalDateTime checkInAt) { this.checkInAt = checkInAt; }
    public LocalDateTime getCheckOutAt() { return checkOutAt; }
    public void setCheckOutAt(LocalDateTime checkOutAt) { this.checkOutAt = checkOutAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
