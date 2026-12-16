package com.bory.gad.visitor.dto;

import java.util.List;

/** 到访登记创建请求。 */
public class VisitorCheckinRequest {

    private Long companyId;

    private Long appointmentId;

    private Long appointmentGuestId;

    private Long visitorId;

    private Long hostEmployeeId;

    private Long hostDeptId;

    private Long visitLocationId;

    private Long entryGateLocationId;

    private String checkinMethod;

    private Boolean identityVerified;

    private String visitReason;

    private String expectedLeaveAt;

    private String remark;

    private List<VisitorCheckinCompanionInput> companions;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getAppointmentGuestId() { return appointmentGuestId; }
    public void setAppointmentGuestId(Long appointmentGuestId) { this.appointmentGuestId = appointmentGuestId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public Long getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(Long hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public Long getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(Long hostDeptId) { this.hostDeptId = hostDeptId; }
    public Long getVisitLocationId() { return visitLocationId; }
    public void setVisitLocationId(Long visitLocationId) { this.visitLocationId = visitLocationId; }
    public Long getEntryGateLocationId() { return entryGateLocationId; }
    public void setEntryGateLocationId(Long entryGateLocationId) { this.entryGateLocationId = entryGateLocationId; }
    public String getCheckinMethod() { return checkinMethod; }
    public void setCheckinMethod(String checkinMethod) { this.checkinMethod = checkinMethod; }
    public Boolean getIdentityVerified() { return identityVerified; }
    public void setIdentityVerified(Boolean identityVerified) { this.identityVerified = identityVerified; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public String getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(String expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<VisitorCheckinCompanionInput> getCompanions() { return companions; }
    public void setCompanions(List<VisitorCheckinCompanionInput> companions) { this.companions = companions; }
}
