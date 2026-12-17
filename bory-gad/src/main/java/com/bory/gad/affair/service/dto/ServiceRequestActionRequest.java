package com.bory.gad.affair.service.dto;

/** 行政服务申请状态动作请求（审核/处理/完成/确认/重开/撤回/取消共用）。 */
public class ServiceRequestActionRequest {

    private String reason;

    private String comment;

    private Long nextHandlerId;

    private String handlingResult;

    private String handlingRemark;

    private String resultDescription;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Long getNextHandlerId() { return nextHandlerId; }
    public void setNextHandlerId(Long nextHandlerId) { this.nextHandlerId = nextHandlerId; }
    public String getHandlingResult() { return handlingResult; }
    public void setHandlingResult(String handlingResult) { this.handlingResult = handlingResult; }
    public String getHandlingRemark() { return handlingRemark; }
    public void setHandlingRemark(String handlingRemark) { this.handlingRemark = handlingRemark; }
    public String getResultDescription() { return resultDescription; }
    public void setResultDescription(String resultDescription) { this.resultDescription = resultDescription; }
}
