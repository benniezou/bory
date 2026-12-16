package com.bory.gad.visitor.dto;

/** 通行事件上报/登记请求。 */
public class VisitorAccessEventReportRequest {

    private Long companyId;

    private Long passId;

    private String passCardNo;

    private Long checkinId;

    private Long locationId;

    private String gateName;

    private String direction;

    private String eventAt;

    private String eventSource;

    private String deviceEventId;

    private String rawEventSnapshot;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getPassId() { return passId; }
    public void setPassId(Long passId) { this.passId = passId; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getGateName() { return gateName; }
    public void setGateName(String gateName) { this.gateName = gateName; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getEventAt() { return eventAt; }
    public void setEventAt(String eventAt) { this.eventAt = eventAt; }
    public String getEventSource() { return eventSource; }
    public void setEventSource(String eventSource) { this.eventSource = eventSource; }
    public String getDeviceEventId() { return deviceEventId; }
    public void setDeviceEventId(String deviceEventId) { this.deviceEventId = deviceEventId; }
    public String getRawEventSnapshot() { return rawEventSnapshot; }
    public void setRawEventSnapshot(String rawEventSnapshot) { this.rawEventSnapshot = rawEventSnapshot; }
}
