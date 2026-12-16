package com.bory.gad.site.office.vo;

/**
 * 办公场所操作历史行。
 *
 * <p>数据库 history 表存的是 JSON 前后快照，这里只抽取前端需要的字段：
 * historyType / operationName / operatorId / operatedAt / reason /
 * beforeStatus / afterStatus / changeSummary。
 */
public class OfficeSiteHistoryVO {

    private String id;

    private String historyType;

    private String operationName;

    private String operatorId;

    private String operatorName;

    private String operatedAt;

    private String reason;

    private String beforeStatus;

    private String afterStatus;

    private String changeSummary;

    public OfficeSiteHistoryVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getHistoryType() {
        return historyType;
    }

    public void setHistoryType(String historyType) {
        this.historyType = historyType;
    }

    public String getOperationName() {
        return operationName;
    }

    public void setOperationName(String operationName) {
        this.operationName = operationName;
    }

    public String getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(String operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }

    public void setOperatorName(String operatorName) {
        this.operatorName = operatorName;
    }

    public String getOperatedAt() {
        return operatedAt;
    }

    public void setOperatedAt(String operatedAt) {
        this.operatedAt = operatedAt;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getBeforeStatus() {
        return beforeStatus;
    }

    public void setBeforeStatus(String beforeStatus) {
        this.beforeStatus = beforeStatus;
    }

    public String getAfterStatus() {
        return afterStatus;
    }

    public void setAfterStatus(String afterStatus) {
        this.afterStatus = afterStatus;
    }

    public String getChangeSummary() {
        return changeSummary;
    }

    public void setChangeSummary(String changeSummary) {
        this.changeSummary = changeSummary;
    }
}
