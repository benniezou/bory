package com.bory.gad.visitor.vo;

import java.util.List;

/** 到访登记出参（详情含同行人员；列表不填充 companions）。 */
public class VisitorCheckinVO {

    private String id;

    private String companyId;

    private String checkinNo;

    private String appointmentId;

    private String appointmentGuestId;

    private String visitorId;

    private String visitorName;

    private String visitorMobile;

    private String organizationName;

    private String identityType;

    private String hostEmployeeId;

    private String hostDeptId;

    private String visitLocationId;

    private String entryGateLocationId;

    private String checkinAt;

    private String checkinMethod;

    private Boolean identityVerified;

    private String verifiedBy;

    private String verifiedAt;

    private String visitReason;

    private Integer actualGuestCount;

    private String expectedLeaveAt;

    private String status;

    private String receptionistId;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<VisitorCheckinCompanionVO> companions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCheckinNo() { return checkinNo; }
    public void setCheckinNo(String checkinNo) { this.checkinNo = checkinNo; }
    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }
    public String getAppointmentGuestId() { return appointmentGuestId; }
    public void setAppointmentGuestId(String appointmentGuestId) { this.appointmentGuestId = appointmentGuestId; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorMobile() { return visitorMobile; }
    public void setVisitorMobile(String visitorMobile) { this.visitorMobile = visitorMobile; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String identityType) { this.identityType = identityType; }
    public String getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(String hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public String getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(String hostDeptId) { this.hostDeptId = hostDeptId; }
    public String getVisitLocationId() { return visitLocationId; }
    public void setVisitLocationId(String visitLocationId) { this.visitLocationId = visitLocationId; }
    public String getEntryGateLocationId() { return entryGateLocationId; }
    public void setEntryGateLocationId(String entryGateLocationId) { this.entryGateLocationId = entryGateLocationId; }
    public String getCheckinAt() { return checkinAt; }
    public void setCheckinAt(String checkinAt) { this.checkinAt = checkinAt; }
    public String getCheckinMethod() { return checkinMethod; }
    public void setCheckinMethod(String checkinMethod) { this.checkinMethod = checkinMethod; }
    public Boolean getIdentityVerified() { return identityVerified; }
    public void setIdentityVerified(Boolean identityVerified) { this.identityVerified = identityVerified; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public Integer getActualGuestCount() { return actualGuestCount; }
    public void setActualGuestCount(Integer actualGuestCount) { this.actualGuestCount = actualGuestCount; }
    public String getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(String expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReceptionistId() { return receptionistId; }
    public void setReceptionistId(String receptionistId) { this.receptionistId = receptionistId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<VisitorCheckinCompanionVO> getCompanions() { return companions; }
    public void setCompanions(List<VisitorCheckinCompanionVO> companions) { this.companions = companions; }
}
