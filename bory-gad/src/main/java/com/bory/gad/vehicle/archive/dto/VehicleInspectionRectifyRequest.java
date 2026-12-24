package com.bory.gad.vehicle.archive.dto;

/** 车辆年检整改完成请求。 */
public class VehicleInspectionRectifyRequest {

    private String remark;

    private String comment;

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
