package com.bory.gad.vehicle.safety.dto;

/** 车辆事故动作请求（调查/处理/结案可选说明）。 */
public class VehicleAccidentActionRequest {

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
