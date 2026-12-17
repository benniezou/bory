package com.bory.gad.meeting.execution.vo;

import java.util.List;

/** 会议服务申请视图（详情附带明细）。 */
public class MeetingServiceRequestVO {

    private String id;

    private String companyId;

    private String serviceNo;

    private String meetingId;

    private String serviceType;

    private String requestedBy;

    private String requiredAt;

    private String serviceLocationId;

    private String serviceDescription;

    private String estimatedCost;

    private String currencyCode;

    private String status;

    private String assignedTo;

    private String confirmedBy;

    private String confirmedAt;

    private String completedAt;

    private String resultDescription;

    private String createdAt;

    private String updatedAt;

    private List<MeetingServiceRequestLineVO> lines;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getServiceNo() { return serviceNo; }
    public void setServiceNo(String serviceNo) { this.serviceNo = serviceNo; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getRequiredAt() { return requiredAt; }
    public void setRequiredAt(String requiredAt) { this.requiredAt = requiredAt; }
    public String getServiceLocationId() { return serviceLocationId; }
    public void setServiceLocationId(String serviceLocationId) { this.serviceLocationId = serviceLocationId; }
    public String getServiceDescription() { return serviceDescription; }
    public void setServiceDescription(String serviceDescription) { this.serviceDescription = serviceDescription; }
    public String getEstimatedCost() { return estimatedCost; }
    public void setEstimatedCost(String estimatedCost) { this.estimatedCost = estimatedCost; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getResultDescription() { return resultDescription; }
    public void setResultDescription(String resultDescription) { this.resultDescription = resultDescription; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<MeetingServiceRequestLineVO> getLines() { return lines; }
    public void setLines(List<MeetingServiceRequestLineVO> lines) { this.lines = lines; }
}
