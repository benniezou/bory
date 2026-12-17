package com.bory.gad.resource.exchange.vo;

/** 办公资源导入明细视图。 */
public class ResourceImportLineVO {

    private String id;

    private String batchId;

    private Integer rowNo;

    private String idempotencyKey;

    private String originalRecordKey;

    private String rawData;

    private String normalizedData;

    private String validationResult;

    private String errorMessage;

    private String duplicateResourceId;

    private String createdResourceId;

    private String status;

    private String importedAt;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }
    public Integer getRowNo() { return rowNo; }
    public void setRowNo(Integer rowNo) { this.rowNo = rowNo; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getOriginalRecordKey() { return originalRecordKey; }
    public void setOriginalRecordKey(String originalRecordKey) { this.originalRecordKey = originalRecordKey; }
    public String getRawData() { return rawData; }
    public void setRawData(String rawData) { this.rawData = rawData; }
    public String getNormalizedData() { return normalizedData; }
    public void setNormalizedData(String normalizedData) { this.normalizedData = normalizedData; }
    public String getValidationResult() { return validationResult; }
    public void setValidationResult(String validationResult) { this.validationResult = validationResult; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getDuplicateResourceId() { return duplicateResourceId; }
    public void setDuplicateResourceId(String duplicateResourceId) { this.duplicateResourceId = duplicateResourceId; }
    public String getCreatedResourceId() { return createdResourceId; }
    public void setCreatedResourceId(String createdResourceId) { this.createdResourceId = createdResourceId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getImportedAt() { return importedAt; }
    public void setImportedAt(String importedAt) { this.importedAt = importedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
