package com.bory.gad.purchase.vo;

import java.util.List;

/** 异常动作留痕出参（详情页时间线）。 */
public class ExceptionActionVO {

    private String id;

    private String exceptionId;

    /** ASSIGN / PROCESS / RESOLVE / SUBMIT_REVIEW / REVIEW_APPROVE / REVIEW_REJECT / CLOSE / REOPEN / ESCALATE / CANCEL。 */
    private String actionCode;

    private String fromStatus;

    private String toStatus;

    private String actionNote;

    private List<String> attachmentRefs;

    private String operatorId;

    private String operatorName;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getExceptionId() { return exceptionId; }
    public void setExceptionId(String exceptionId) { this.exceptionId = exceptionId; }
    public String getActionCode() { return actionCode; }
    public void setActionCode(String actionCode) { this.actionCode = actionCode; }
    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public String getActionNote() { return actionNote; }
    public void setActionNote(String actionNote) { this.actionNote = actionNote; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
