package com.bory.gad.dorm.base.dto;

/** 宿舍设施状态变更请求（NORMAL/FAULTY/MAINTENANCE 互转，三者可转 RETIRED，RETIRED 终态）。 */
public class DormFacilityStatusRequest {

    private String targetStatus;

    private String status;

    private String reason;

    private String changeReason;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
