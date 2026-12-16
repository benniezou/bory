package com.bory.gad.visitor.vo;

import java.util.List;

/**
 * 访客来访单出参（05.2 预约 / 05.3 申请 / 05.4 审核共用）。
 *
 * <p>ID / 时间一律字符串出；guests / requirements / reviews 仅详情接口填充，列表为 null。
 */
public class VisitorAppointmentVO {

    private String id;

    private String companyId;

    private String appointmentNo;

    private String sourceType;

    private String appointmentType;

    private String visitSubject;

    private String visitPurpose;

    private String visitorId;

    private String visitorName;

    private String visitorMobile;

    private String visitorOrgName;

    private Integer visitorCount;

    private String hostEmployeeId;

    private String hostDeptId;

    private String receptionDeptId;

    private String expectedArrivalAt;

    private String expectedLeaveAt;

    private String visitLocationId;

    private String entryGateLocationId;

    private String meetingId;

    private String status;

    private String submittedAt;

    private String confirmedBy;

    private String confirmedAt;

    private String confirmResult;

    private String confirmComment;

    private String cancelReason;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<VisitorAppointmentGuestVO> guests;

    private List<VisitorAppointmentRequirementVO> requirements;

    private List<VisitorAppointmentReviewVO> reviews;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getAppointmentNo() { return appointmentNo; }
    public void setAppointmentNo(String appointmentNo) { this.appointmentNo = appointmentNo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getAppointmentType() { return appointmentType; }
    public void setAppointmentType(String appointmentType) { this.appointmentType = appointmentType; }
    public String getVisitSubject() { return visitSubject; }
    public void setVisitSubject(String visitSubject) { this.visitSubject = visitSubject; }
    public String getVisitPurpose() { return visitPurpose; }
    public void setVisitPurpose(String visitPurpose) { this.visitPurpose = visitPurpose; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorMobile() { return visitorMobile; }
    public void setVisitorMobile(String visitorMobile) { this.visitorMobile = visitorMobile; }
    public String getVisitorOrgName() { return visitorOrgName; }
    public void setVisitorOrgName(String visitorOrgName) { this.visitorOrgName = visitorOrgName; }
    public Integer getVisitorCount() { return visitorCount; }
    public void setVisitorCount(Integer visitorCount) { this.visitorCount = visitorCount; }
    public String getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(String hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public String getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(String hostDeptId) { this.hostDeptId = hostDeptId; }
    public String getReceptionDeptId() { return receptionDeptId; }
    public void setReceptionDeptId(String receptionDeptId) { this.receptionDeptId = receptionDeptId; }
    public String getExpectedArrivalAt() { return expectedArrivalAt; }
    public void setExpectedArrivalAt(String expectedArrivalAt) { this.expectedArrivalAt = expectedArrivalAt; }
    public String getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(String expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public String getVisitLocationId() { return visitLocationId; }
    public void setVisitLocationId(String visitLocationId) { this.visitLocationId = visitLocationId; }
    public String getEntryGateLocationId() { return entryGateLocationId; }
    public void setEntryGateLocationId(String entryGateLocationId) { this.entryGateLocationId = entryGateLocationId; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getConfirmResult() { return confirmResult; }
    public void setConfirmResult(String confirmResult) { this.confirmResult = confirmResult; }
    public String getConfirmComment() { return confirmComment; }
    public void setConfirmComment(String confirmComment) { this.confirmComment = confirmComment; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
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
    public List<VisitorAppointmentGuestVO> getGuests() { return guests; }
    public void setGuests(List<VisitorAppointmentGuestVO> guests) { this.guests = guests; }
    public List<VisitorAppointmentRequirementVO> getRequirements() { return requirements; }
    public void setRequirements(List<VisitorAppointmentRequirementVO> requirements) { this.requirements = requirements; }
    public List<VisitorAppointmentReviewVO> getReviews() { return reviews; }
    public void setReviews(List<VisitorAppointmentReviewVO> reviews) { this.reviews = reviews; }
}
