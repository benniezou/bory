package com.bory.gad.canteen.meal.vo;

/** 就餐导入明细视图。 */
public class CanteenMealImportLineVO {

    private String id;
    private String batchId;
    private String lineNo;
    private String sourceRecordNo;
    private String sourceSnapshot;
    private String normalizedSnapshot;
    private String targetMealRecordId;
    private String lineStatus;
    private String errorMessage;
    private String idempotencyKey;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }
    public String getLineNo() { return lineNo; }
    public void setLineNo(String lineNo) { this.lineNo = lineNo; }
    public String getSourceRecordNo() { return sourceRecordNo; }
    public void setSourceRecordNo(String sourceRecordNo) { this.sourceRecordNo = sourceRecordNo; }
    public String getSourceSnapshot() { return sourceSnapshot; }
    public void setSourceSnapshot(String sourceSnapshot) { this.sourceSnapshot = sourceSnapshot; }
    public String getNormalizedSnapshot() { return normalizedSnapshot; }
    public void setNormalizedSnapshot(String normalizedSnapshot) { this.normalizedSnapshot = normalizedSnapshot; }
    public String getTargetMealRecordId() { return targetMealRecordId; }
    public void setTargetMealRecordId(String targetMealRecordId) { this.targetMealRecordId = targetMealRecordId; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
