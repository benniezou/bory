package com.bory.gad.resource.exchange.dto;

/** 办公资源导入明细请求（gad_resource_import_line）。 */
public class ResourceImportLineRequest {

    private Integer rowNo;

    private String idempotencyKey;

    private String originalRecordKey;

    private String rawData;

    private String normalizedData;

    private String validationResult;

    private String errorMessage;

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
}
