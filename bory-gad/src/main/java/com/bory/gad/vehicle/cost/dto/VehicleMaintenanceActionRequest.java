package com.bory.gad.vehicle.cost.dto;

/** 维修保养单动作请求（取消原因等可选说明）。 */
public class VehicleMaintenanceActionRequest {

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
