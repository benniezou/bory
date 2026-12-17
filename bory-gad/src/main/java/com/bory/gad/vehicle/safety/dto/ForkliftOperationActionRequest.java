package com.bory.gad.vehicle.safety.dto;

/** 叉车运行取消请求（可选原因）。 */
public class ForkliftOperationActionRequest {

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
