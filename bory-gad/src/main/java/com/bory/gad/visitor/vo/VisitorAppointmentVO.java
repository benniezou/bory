package com.bory.gad.visitor.vo;

import java.util.List;

/**
 * 访客来访单出参（05.2 预约 / 05.3 申请 / 05.4 审核共用）。
 *
 * <p>ID / 时间一律字符串出；guests / requirements / reviews 仅详情接口填充，列表为 null。
 */
public class VisitorAppointmentVO {

    private String id;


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

    private String visitReason;

    private String receptionistId;

    private Integer actualGuestCount;

    private String checkinNo;

    private String checkinAt;

    private String checkinMethod;

    private String checkinRemark;

    private Boolean identityVerified;

    private String verifiedBy;

    private String verifiedAt;

    private String checkoutNo;

    private String checkoutAt;

    private String checkoutGateLocationId;

    private String checkoutMethod;

    private Boolean passReturned;

    private Boolean belongingsChecked;

    private Boolean vehicleChecked;

    private Boolean hostConfirmed;

    private String checkoutOperatorId;

    private String checkoutResult;

    private String exceptionNote;

    private String passNo;

    private String passType;

    private String passCardNo;

    private String passIssuedAt;

    private String passValidFrom;

    private String passValidTo;

    private String passStatus;

    private String passIssuedBy;

    private String passReturnedAt;

    private String passReturnedBy;

    private String passRevokedAt;

    private String passRevokedBy;

    private String passRevokeReason;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<VisitorAppointmentGuestVO> guests;

    private List<VisitorAppointmentRequirementVO> requirements;

    private List<VisitorAppointmentReviewVO> reviews;

    private List<BelongingVO> belongings;

    private List<VehicleVO> vehicles;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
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
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public String getReceptionistId() { return receptionistId; }
    public void setReceptionistId(String receptionistId) { this.receptionistId = receptionistId; }
    public Integer getActualGuestCount() { return actualGuestCount; }
    public void setActualGuestCount(Integer actualGuestCount) { this.actualGuestCount = actualGuestCount; }
    public String getCheckinNo() { return checkinNo; }
    public void setCheckinNo(String checkinNo) { this.checkinNo = checkinNo; }
    public String getCheckinAt() { return checkinAt; }
    public void setCheckinAt(String checkinAt) { this.checkinAt = checkinAt; }
    public String getCheckinMethod() { return checkinMethod; }
    public void setCheckinMethod(String checkinMethod) { this.checkinMethod = checkinMethod; }
    public String getCheckinRemark() { return checkinRemark; }
    public void setCheckinRemark(String checkinRemark) { this.checkinRemark = checkinRemark; }
    public Boolean getIdentityVerified() { return identityVerified; }
    public void setIdentityVerified(Boolean identityVerified) { this.identityVerified = identityVerified; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getCheckoutNo() { return checkoutNo; }
    public void setCheckoutNo(String checkoutNo) { this.checkoutNo = checkoutNo; }
    public String getCheckoutAt() { return checkoutAt; }
    public void setCheckoutAt(String checkoutAt) { this.checkoutAt = checkoutAt; }
    public String getCheckoutGateLocationId() { return checkoutGateLocationId; }
    public void setCheckoutGateLocationId(String checkoutGateLocationId) { this.checkoutGateLocationId = checkoutGateLocationId; }
    public String getCheckoutMethod() { return checkoutMethod; }
    public void setCheckoutMethod(String checkoutMethod) { this.checkoutMethod = checkoutMethod; }
    public Boolean getPassReturned() { return passReturned; }
    public void setPassReturned(Boolean passReturned) { this.passReturned = passReturned; }
    public Boolean getBelongingsChecked() { return belongingsChecked; }
    public void setBelongingsChecked(Boolean belongingsChecked) { this.belongingsChecked = belongingsChecked; }
    public Boolean getVehicleChecked() { return vehicleChecked; }
    public void setVehicleChecked(Boolean vehicleChecked) { this.vehicleChecked = vehicleChecked; }
    public Boolean getHostConfirmed() { return hostConfirmed; }
    public void setHostConfirmed(Boolean hostConfirmed) { this.hostConfirmed = hostConfirmed; }
    public String getCheckoutOperatorId() { return checkoutOperatorId; }
    public void setCheckoutOperatorId(String checkoutOperatorId) { this.checkoutOperatorId = checkoutOperatorId; }
    public String getCheckoutResult() { return checkoutResult; }
    public void setCheckoutResult(String checkoutResult) { this.checkoutResult = checkoutResult; }
    public String getExceptionNote() { return exceptionNote; }
    public void setExceptionNote(String exceptionNote) { this.exceptionNote = exceptionNote; }
    public String getPassNo() { return passNo; }
    public void setPassNo(String passNo) { this.passNo = passNo; }
    public String getPassType() { return passType; }
    public void setPassType(String passType) { this.passType = passType; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public String getPassIssuedAt() { return passIssuedAt; }
    public void setPassIssuedAt(String passIssuedAt) { this.passIssuedAt = passIssuedAt; }
    public String getPassValidFrom() { return passValidFrom; }
    public void setPassValidFrom(String passValidFrom) { this.passValidFrom = passValidFrom; }
    public String getPassValidTo() { return passValidTo; }
    public void setPassValidTo(String passValidTo) { this.passValidTo = passValidTo; }
    public String getPassStatus() { return passStatus; }
    public void setPassStatus(String passStatus) { this.passStatus = passStatus; }
    public String getPassIssuedBy() { return passIssuedBy; }
    public void setPassIssuedBy(String passIssuedBy) { this.passIssuedBy = passIssuedBy; }
    public String getPassReturnedAt() { return passReturnedAt; }
    public void setPassReturnedAt(String passReturnedAt) { this.passReturnedAt = passReturnedAt; }
    public String getPassReturnedBy() { return passReturnedBy; }
    public void setPassReturnedBy(String passReturnedBy) { this.passReturnedBy = passReturnedBy; }
    public String getPassRevokedAt() { return passRevokedAt; }
    public void setPassRevokedAt(String passRevokedAt) { this.passRevokedAt = passRevokedAt; }
    public String getPassRevokedBy() { return passRevokedBy; }
    public void setPassRevokedBy(String passRevokedBy) { this.passRevokedBy = passRevokedBy; }
    public String getPassRevokeReason() { return passRevokeReason; }
    public void setPassRevokeReason(String passRevokeReason) { this.passRevokeReason = passRevokeReason; }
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
    public List<BelongingVO> getBelongings() { return belongings; }
    public void setBelongings(List<BelongingVO> belongings) { this.belongings = belongings; }
    public List<VehicleVO> getVehicles() { return vehicles; }
    public void setVehicles(List<VehicleVO> vehicles) { this.vehicles = vehicles; }
}
