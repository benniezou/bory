package com.bory.gad.meeting.execution.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 会议服务申请新增/修改请求（gad_meeting_service_request + gad_meeting_service_request_line）。 */
public class MeetingServiceRequestUpsertRequest {

    private Long companyId;

    /** 服务申请单号由系统自动发号（GAD_MEETING_SERVICE），手工传入将被拒绝 */
    private String serviceNo;

    private Long meetingId;

    /** EQUIPMENT/REFRESHMENT/CATERING/ROOM_SETUP/ONSITE_SUPPORT/OTHER */
    private String serviceType;

    /** 申请人；为空时默认当前操作人 */
    private Long requestedBy;

    /** 要求完成时间（必填） */
    private LocalDateTime requiredAt;

    /** 服务地点 md_location.id */
    private Long serviceLocationId;

    private String serviceDescription;

    /** 预计费用（>= 0） */
    private BigDecimal estimatedCost;

    private String currencyCode;

    /**
     * 服务申请明细（整单替换：新增与修改均以本次提交的列表为准，null 视为空列表；
     * 修改时仅 DRAFT 状态允许）。
     */
    private List<MeetingServiceRequestLineRequest> lines;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getServiceNo() { return serviceNo; }
    public void setServiceNo(String serviceNo) { this.serviceNo = serviceNo; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public Long getRequestedBy() { return requestedBy; }
    public void setRequestedBy(Long requestedBy) { this.requestedBy = requestedBy; }
    public LocalDateTime getRequiredAt() { return requiredAt; }
    public void setRequiredAt(LocalDateTime requiredAt) { this.requiredAt = requiredAt; }
    public Long getServiceLocationId() { return serviceLocationId; }
    public void setServiceLocationId(Long serviceLocationId) { this.serviceLocationId = serviceLocationId; }
    public String getServiceDescription() { return serviceDescription; }
    public void setServiceDescription(String serviceDescription) { this.serviceDescription = serviceDescription; }
    public BigDecimal getEstimatedCost() { return estimatedCost; }
    public void setEstimatedCost(BigDecimal estimatedCost) { this.estimatedCost = estimatedCost; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public List<MeetingServiceRequestLineRequest> getLines() { return lines; }
    public void setLines(List<MeetingServiceRequestLineRequest> lines) { this.lines = lines; }
}
