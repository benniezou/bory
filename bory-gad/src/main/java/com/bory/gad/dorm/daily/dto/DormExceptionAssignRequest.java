package com.bory.gad.dorm.daily.dto;

/** 宿舍业务异常指派请求（OPEN/PROCESSING 可用，PROCESSING 可重新指派）。 */
public class DormExceptionAssignRequest {

    private Long companyId;
    private Long assignedTo;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
