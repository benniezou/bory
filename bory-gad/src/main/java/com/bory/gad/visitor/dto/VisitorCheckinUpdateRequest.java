package com.bory.gad.visitor.dto;

/** 到访登记修改请求（仅更新非 null 字段）。 */
public class VisitorCheckinUpdateRequest {

    private Long id;

    private Long companyId;

    private Integer version;

    private Long hostEmployeeId;

    private Long hostDeptId;

    private Long visitLocationId;

    private Long entryGateLocationId;

    private String visitReason;

    private String expectedLeaveAt;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getHostEmployeeId() { return hostEmployeeId; }
    public void setHostEmployeeId(Long hostEmployeeId) { this.hostEmployeeId = hostEmployeeId; }
    public Long getHostDeptId() { return hostDeptId; }
    public void setHostDeptId(Long hostDeptId) { this.hostDeptId = hostDeptId; }
    public Long getVisitLocationId() { return visitLocationId; }
    public void setVisitLocationId(Long visitLocationId) { this.visitLocationId = visitLocationId; }
    public Long getEntryGateLocationId() { return entryGateLocationId; }
    public void setEntryGateLocationId(Long entryGateLocationId) { this.entryGateLocationId = entryGateLocationId; }
    public String getVisitReason() { return visitReason; }
    public void setVisitReason(String visitReason) { this.visitReason = visitReason; }
    public String getExpectedLeaveAt() { return expectedLeaveAt; }
    public void setExpectedLeaveAt(String expectedLeaveAt) { this.expectedLeaveAt = expectedLeaveAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
