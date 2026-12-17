package com.bory.gad.meeting.core.dto;

/**
 * 参会人员新增/修改请求（gad_meeting_attendee）。
 *
 * <p>attendee_name/dept_id/mobile/email 为快照字段，仅在新增与编辑快照信息时写入；
 * attendee_type/employee_id/visitor_id/meeting_id 创建后不可变更。
 */
public class MeetingAttendeeUpsertRequest {

    private Long companyId;

    /** 会议ID（新增必填；修改时如传入必须与原记录一致） */
    private Long meetingId;

    /** INTERNAL/EXTERNAL（新增必填；修改时不可变更） */
    private String attendeeType;

    /** 内部员工HRM ID（INTERNAL 必填） */
    private Long employeeId;

    /** 外部访客GAD-05 ID（EXTERNAL 可选） */
    private Long visitorId;

    private String attendeeName;

    private Long deptId;

    private String mobile;

    private String email;

    /** HOST/CHAIRMAN/ATTENDEE/OBSERVER/RECORDER，默认 ATTENDEE */
    private String attendeeRole;

    /** 是否必须参会：0/1，默认 1 */
    private Integer isRequired;

    private String remark;

    /** 变更原因（写入变更历史 change_reason） */
    private String changeReason;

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
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
