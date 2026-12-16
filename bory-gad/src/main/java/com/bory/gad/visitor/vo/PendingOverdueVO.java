package com.bory.gad.visitor.vo;

/** 超时待核实离访出参（超时 2 小时未离厂且未登记离厂）。 */
public class PendingOverdueVO {

    private String checkinId;

    private String checkinNo;

    private String visitorId;

    private String visitorName;

    private String organizationName;

    private String hostEmployeeId;

    private String checkinAt;

    private String expectedLeaveAt;

    /** 已超时小时数（整数，向下取整） */
    private String overdueHours;

    public String getCheckinId() { return checkinId; }
    public void setCheckinId(String checkinId) { this.checkinId = checkinId; }
    public String getCheckinNo() { return checkinNo; }
    public void setCheckinNo(String checkinNo) { this.checkinNo = checkinNo; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(String hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public String getCheckinAt() { return checkinAt; }
    public void setCheckinAt(String checkinAt) { this.checkinAt = checkinAt; }
    public String getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(String expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public String getOverdueHours() { return overdueHours; }
    public void setOverdueHours(String overdueHours) { this.overdueHours = overdueHours; }
}
