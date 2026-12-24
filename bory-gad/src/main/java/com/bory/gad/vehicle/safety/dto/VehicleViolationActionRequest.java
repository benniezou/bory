package com.bory.gad.vehicle.safety.dto;

/** 车辆违章动作请求（处理/申诉/完成/取消可选说明）。 */
public class VehicleViolationActionRequest {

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
