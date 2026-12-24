package com.bory.gad.visitor.vo;

/** 通行证变更历史出参。 */
public class VisitorPassHistoryVO {

    private String id;

    private String passId;

    private String changeType;

    private String beforeSnapshot;

    private String afterSnapshot;

    private String changeReason;

    private String operatorId;

    private String operatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPassId() { return passId; }
    public void setPassId(String passId) { this.passId = passId; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public String getBeforeSnapshot() { return beforeSnapshot; }
    public void setBeforeSnapshot(String beforeSnapshot) { this.beforeSnapshot = beforeSnapshot; }
    public String getAfterSnapshot() { return afterSnapshot; }
    public void setAfterSnapshot(String afterSnapshot) { this.afterSnapshot = afterSnapshot; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getOperatedAt() { return operatedAt; }
    public void setOperatedAt(String operatedAt) { this.operatedAt = operatedAt; }
}
