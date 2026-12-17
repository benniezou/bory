package com.bory.gad.meeting.core.vo;

/** 会议参会人员视图。 */
public class MeetingAttendeeVO {

    private String id;

    private String companyId;

    private String meetingId;

    private String attendeeType;

    private String employeeId;

    private String visitorId;

    private String attendeeName;

    private String deptId;

    private String mobile;

    private String email;

    private String attendeeRole;

    private Integer isRequired;

    private String invitationStatus;

    private String attendanceStatus;

    private String checkInAt;

    private String checkOutAt;

    private String remark;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getAttendeeType() { return attendeeType; }
    public void setAttendeeType(String attendeeType) { this.attendeeType = attendeeType; }
    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getAttendeeName() { return attendeeName; }
    public void setAttendeeName(String attendeeName) { this.attendeeName = attendeeName; }
    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }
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
    public String getCheckInAt() { return checkInAt; }
    public void setCheckInAt(String checkInAt) { this.checkInAt = checkInAt; }
    public String getCheckOutAt() { return checkOutAt; }
    public void setCheckOutAt(String checkOutAt) { this.checkOutAt = checkOutAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
