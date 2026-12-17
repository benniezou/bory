package com.bory.gad.vehicle.archive.dto;

/** 车辆合同动作请求（终止）。 */
public class VehicleContractActionRequest {

    private String reason;

    private String comment;

    private String remark;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
