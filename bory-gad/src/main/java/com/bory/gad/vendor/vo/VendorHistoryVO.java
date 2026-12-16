package com.bory.gad.vendor.vo;

/**
 * 历史记录行（状态历史与操作历史共用）。
 *
 * <p>两类记录字段不同，用 recordType 区分，而不是让前端猜哪个字段为空：
 * <ul>
 *   <li>STATUS：`fromStatus/toStatus/beforeVersion/afterVersion/reason` 有值；</li>
 *   <li>OPERATION：`beforeData/afterData` 是 JSON 快照，`reason` 恒为 null
 *       （gad_service_provider_history 没有 reason 列，原因记在状态历史里）。</li>
 * </ul>
 *
 * <p>`operatorName` 取写入时的快照列 `operator_name_snapshot`，不回查 HRM：
 * 员工改名后历史显示不应跟着变。
 */
public class VendorHistoryVO {

    private String id;

    /** STATUS / OPERATION。 */
    private String recordType;

    private String actionCode;

    private String actionName;

    private String description;

    private String fromStatus;

    private String toStatus;

    private Integer beforeVersion;

    private Integer afterVersion;

    private String reason;

    private String beforeData;

    private String afterData;

    private String operatorId;

    private String operatorName;

    private String operatedAt;

    public VendorHistoryVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRecordType() {
        return recordType;
    }

    public void setRecordType(String recordType) {
        this.recordType = recordType;
    }

    public String getActionCode() {
        return actionCode;
    }

    public void setActionCode(String actionCode) {
        this.actionCode = actionCode;
    }

    public String getActionName() {
        return actionName;
    }

    public void setActionName(String actionName) {
        this.actionName = actionName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(String fromStatus) {
        this.fromStatus = fromStatus;
    }

    public String getToStatus() {
        return toStatus;
    }

    public void setToStatus(String toStatus) {
        this.toStatus = toStatus;
    }

    public Integer getBeforeVersion() {
        return beforeVersion;
    }

    public void setBeforeVersion(Integer beforeVersion) {
        this.beforeVersion = beforeVersion;
    }

    public Integer getAfterVersion() {
        return afterVersion;
    }

    public void setAfterVersion(Integer afterVersion) {
        this.afterVersion = afterVersion;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getBeforeData() {
        return beforeData;
    }

    public void setBeforeData(String beforeData) {
        this.beforeData = beforeData;
    }

    public String getAfterData() {
        return afterData;
    }

    public void setAfterData(String afterData) {
        this.afterData = afterData;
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
}
