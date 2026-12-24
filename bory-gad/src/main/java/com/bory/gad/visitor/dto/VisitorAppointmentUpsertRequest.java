package com.bory.gad.visitor.dto;

import java.util.List;

/**
 * 访客来访单新增 / 修改 / 变更请求（05.2 预约 / 05.3 申请共用）。
 *
 * <p>单号、状态、来源类型（预约页由控制器固定）由服务端生成，不接受前端随意指定；
 * sourceType 仅申请页使用：空或 APPLICATION=来访申请，WALK_IN=临时来访。
 */
public class VisitorAppointmentUpsertRequest {

    private Long id;


    /** 乐观锁版本（修改 / 变更时必填） */
    private Integer version;

    /** 仅来访申请页使用：APPLICATION / WALK_IN（可空，缺省 APPLICATION） */
    private String sourceType;

    /** 来访类型：NORMAL/MEETING/INTERVIEW/DELIVERY/SERVICE/OTHER，缺省 NORMAL */
    private String appointmentType;

    private String visitSubject;

    private String visitPurpose;

    private String visitorName;

    private String visitorMobile;

    private String visitorOrgName;

    private String visitReason;

    private Long receptionistId;

    private Integer visitorCount;

    private Long hostEmployeeId;

    private Long hostDeptId;

    private Long receptionDeptId;

    /** 预计到访时间（yyyy-MM-dd HH:mm:ss / yyyy-MM-dd）必填 */
    private String expectedArrivalAt;

    /** 预计离开时间（可空，非空须晚于预计到访时间） */
    private String expectedLeaveAt;

    private Long visitLocationId;

    private Long entryGateLocationId;

    private Long meetingId;

    private String remark;

    private List<VisitorAppointmentGuestInput> guests;

    private List<VisitorAppointmentRequirementInput> requirements;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getAppointmentType() { return appointmentType; }
    public void setAppointmentType(String appointmentType) { this.appointmentType = appointmentType; }
    public String getVisitSubject() { return visitSubject; }
    public void setVisitSubject(String visitSubject) { this.visitSubject = visitSubject; }
    public String getVisitPurpose() { return visitPurpose; }
    public void setVisitPurpose(String visitPurpose) { this.visitPurpose = visitPurpose; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorMobile() { return visitorMobile; }
    public void setVisitorMobile(String visitorMobile) { this.visitorMobile = visitorMobile; }
    public String getVisitorOrgName() { return visitorOrgName; }
    public void setVisitorOrgName(String visitorOrgName) { this.visitorOrgName = visitorOrgName; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public Long getReceptionistId() { return receptionistId; }
    public void setReceptionistId(Long receptionistId) { this.receptionistId = receptionistId; }
    public Integer getVisitorCount() { return visitorCount; }
    public void setVisitorCount(Integer visitorCount) { this.visitorCount = visitorCount; }
    public Long getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(Long hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public Long getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(Long hostDeptId) { this.hostDeptId = hostDeptId; }
    public Long getReceptionDeptId() { return receptionDeptId; }
    public void setReceptionDeptId(Long receptionDeptId) { this.receptionDeptId = receptionDeptId; }
    public String getExpectedArrivalAt() { return expectedArrivalAt; }
    public void setExpectedArrivalAt(String expectedArrivalAt) { this.expectedArrivalAt = expectedArrivalAt; }
    public String getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(String expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public Long getVisitLocationId() { return visitLocationId; }
    public void setVisitLocationId(Long visitLocationId) { this.visitLocationId = visitLocationId; }
    public Long getEntryGateLocationId() { return entryGateLocationId; }
    public void setEntryGateLocationId(Long entryGateLocationId) { this.entryGateLocationId = entryGateLocationId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<VisitorAppointmentGuestInput> getGuests() { return guests; }
    public void setGuests(List<VisitorAppointmentGuestInput> guests) { this.guests = guests; }
    public List<VisitorAppointmentRequirementInput> getRequirements() { return requirements; }
    public void setRequirements(List<VisitorAppointmentRequirementInput> requirements) { this.requirements = requirements; }
}
