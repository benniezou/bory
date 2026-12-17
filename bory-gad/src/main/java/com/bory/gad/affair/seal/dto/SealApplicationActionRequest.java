package com.bory.gad.affair.seal.dto;

/** 用印申请取消请求。 */
public class SealApplicationActionRequest {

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
