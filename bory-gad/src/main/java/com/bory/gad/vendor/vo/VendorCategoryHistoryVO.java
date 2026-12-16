package com.bory.gad.vendor.vo;

/**
 * 分类操作历史。
 *
 * <p>快照是 JSON 字符串原样返回（前端自行 `JSON.parse`），不在后端拆成键值对：
 * 快照结构随操作类型变化（删除没有 after、移动只有路径/层级不同），
 * 拆成固定字段会让 VO 变成「字段全集 + 一堆 null」。
 */
public class VendorCategoryHistoryVO {

    private String id;

    private String categoryId;

    private String operationCode;

    private String operationDescription;

    private String beforeSnapshot;

    private String afterSnapshot;

    private String reason;

    private String operatorId;

    private String operatorNameSnapshot;

    private String operatedAt;

    public VendorCategoryHistoryVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public String getOperationCode() {
        return operationCode;
    }

    public void setOperationCode(String operationCode) {
        this.operationCode = operationCode;
    }

    public String getOperationDescription() {
        return operationDescription;
    }

    public void setOperationDescription(String operationDescription) {
        this.operationDescription = operationDescription;
    }

    public String getBeforeSnapshot() {
        return beforeSnapshot;
    }

    public void setBeforeSnapshot(String beforeSnapshot) {
        this.beforeSnapshot = beforeSnapshot;
    }

    public String getAfterSnapshot() {
        return afterSnapshot;
    }

    public void setAfterSnapshot(String afterSnapshot) {
        this.afterSnapshot = afterSnapshot;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(String operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorNameSnapshot() {
        return operatorNameSnapshot;
    }

    public void setOperatorNameSnapshot(String operatorNameSnapshot) {
        this.operatorNameSnapshot = operatorNameSnapshot;
    }

    public String getOperatedAt() {
        return operatedAt;
    }

    public void setOperatedAt(String operatedAt) {
        this.operatedAt = operatedAt;
    }
}
