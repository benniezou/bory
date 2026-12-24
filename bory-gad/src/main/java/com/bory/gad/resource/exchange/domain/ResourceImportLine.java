package com.bory.gad.resource.exchange.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD办公资源导入明细（gad_resource_import_line）。
 */
@TableName("gad_resource_import_line")
public class ResourceImportLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("batch_id")
    private Long batchId;

    @TableField("row_no")
    private Integer rowNo;

    @TableField("idempotency_key")
    private String idempotencyKey;

    @TableField("original_record_key")
    private String originalRecordKey;

    @TableField("raw_data")
    private String rawData;

    @TableField("normalized_data")
    private String normalizedData;

    @TableField("validation_result")
    private String validationResult;

    @TableField("error_message")
    private String errorMessage;

    @TableField("duplicate_resource_id")
    private Long duplicateResourceId;

    @TableField("created_resource_id")
    private Long createdResourceId;

    @TableField("status")
    private String status;

    @TableField("imported_at")
    private LocalDateTime importedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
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
    public Long getDuplicateResourceId() { return duplicateResourceId; }
    public void setDuplicateResourceId(Long duplicateResourceId) { this.duplicateResourceId = duplicateResourceId; }
    public Long getCreatedResourceId() { return createdResourceId; }
    public void setCreatedResourceId(Long createdResourceId) { this.createdResourceId = createdResourceId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getImportedAt() { return importedAt; }
    public void setImportedAt(LocalDateTime importedAt) { this.importedAt = importedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
