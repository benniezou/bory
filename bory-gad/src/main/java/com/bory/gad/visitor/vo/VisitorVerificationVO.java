package com.bory.gad.visitor.vo;

import java.util.List;

/** 身份核验列表行（已确认来访单）。 */
public class VisitorVerificationVO {

    private String id;

    private String companyId;

    private String appointmentNo;

    private String sourceType;

    private String visitSubject;

    private String visitorId;

    private String visitorName;

    private String visitorOrgName;

    private Integer visitorCount;

    private String hostEmployeeId;

    private String hostDeptId;

    private String expectedArrivalAt;

    private String expectedLeaveAt;

    private String status;

    private List<VisitorVerificationGuestVO> guests;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getAppointmentNo() { return appointmentNo; }
    public void setAppointmentNo(String appointmentNo) { this.appointmentNo = appointmentNo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getVisitSubject() { return visitSubject; }
    public void setVisitSubject(String visitSubject) { this.visitSubject = visitSubject; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getVisitorOrgName() { return visitorOrgName; }
    public void setVisitorOrgName(String visitorOrgName) { this.visitorOrgName = visitorOrgName; }
    public Integer getVisitorCount() { return visitorCount; }
    public void setVisitorCount(Integer visitorCount) { this.visitorCount = visitorCount; }
    public String getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(String hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public String getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(String hostDeptId) { this.hostDeptId = hostDeptId; }
    public String getExpectedArrivalAt() { return expectedArrivalAt; }
    public void setExpectedArrivalAt(String expectedArrivalAt) { this.expectedArrivalAt = expectedArrivalAt; }
    public String getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(String expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public List<VisitorVerificationGuestVO> getGuests() { return guests; }
    public void setGuests(List<VisitorVerificationGuestVO> guests) { this.guests = guests; }
}
