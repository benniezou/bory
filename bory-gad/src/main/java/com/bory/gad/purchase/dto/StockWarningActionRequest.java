package com.bory.gad.purchase.dto;

/** 预警处理动作请求：确认/处理/关闭/忽略/重新打开共用，按动作取对应字段。 */
public class StockWarningActionRequest {

    /** 处理说明或忽略原因 */
    private String handlingResult;

    /** 关闭时可选关联采购申请 */
    private Long relatedRequestId;

    /** 重新打开原因 */
    private String reason;

    public String getHandlingResult() { return handlingResult; }
    public void setHandlingResult(String handlingResult) { this.handlingResult = handlingResult; }
    public Long getRelatedRequestId() { return relatedRequestId; }
    public void setRelatedRequestId(Long relatedRequestId) { this.relatedRequestId = relatedRequestId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
