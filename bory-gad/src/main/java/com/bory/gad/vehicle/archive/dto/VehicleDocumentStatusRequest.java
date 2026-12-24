package com.bory.gad.vehicle.archive.dto;

/** 车辆证照状态变更请求。 */
public class VehicleDocumentStatusRequest {

    /** VALID/EXPIRED/REVOKED */
    private String targetStatus;

    private String status;

    private String reason;

    private String comment;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
