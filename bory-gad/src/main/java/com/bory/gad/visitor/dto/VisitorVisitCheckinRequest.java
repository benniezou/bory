package com.bory.gad.visitor.dto;

/** 统一来访管理：入访登记请求。 */
public class VisitorVisitCheckinRequest {

    private Integer version;

    private String checkinMethod;

    private Boolean identityVerified;

    private String visitReason;

    private Long receptionistId;

    private Integer actualGuestCount;

    private String remark;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getCheckinMethod() { return checkinMethod; }
    public void setCheckinMethod(String checkinMethod) { this.checkinMethod = checkinMethod; }
    public Boolean getIdentityVerified() { return identityVerified; }
    public void setIdentityVerified(Boolean identityVerified) { this.identityVerified = identityVerified; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public Long getReceptionistId() { return receptionistId; }
    public void setReceptionistId(Long receptionistId) { this.receptionistId = receptionistId; }
    public Integer getActualGuestCount() { return actualGuestCount; }
    public void setActualGuestCount(Integer actualGuestCount) { this.actualGuestCount = actualGuestCount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
