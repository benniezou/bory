package com.bory.gad.canteen.meal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 餐厅就餐记录导入明细（gad_canteen_meal_import_line）。
 *
 * <p>明细表无 company_id，公司隔离通过所属导入批次校验。
 */
@TableName("gad_canteen_meal_import_line")
public class CanteenMealImportLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("batch_id")
    private Long batchId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("source_record_no")
    private String sourceRecordNo;

    @TableField("source_snapshot")
    private String sourceSnapshot;

    @TableField("normalized_snapshot")
    private String normalizedSnapshot;

    @TableField("target_meal_record_id")
    private Long targetMealRecordId;

    @TableField("line_status")
    private String lineStatus;

    @TableField("error_message")
    private String errorMessage;

    @TableField("idempotency_key")
    private String idempotencyKey;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getSourceRecordNo() { return sourceRecordNo; }
    public void setSourceRecordNo(String sourceRecordNo) { this.sourceRecordNo = sourceRecordNo; }
    public String getSourceSnapshot() { return sourceSnapshot; }
    public void setSourceSnapshot(String sourceSnapshot) { this.sourceSnapshot = sourceSnapshot; }
    public String getNormalizedSnapshot() { return normalizedSnapshot; }
    public void setNormalizedSnapshot(String normalizedSnapshot) { this.normalizedSnapshot = normalizedSnapshot; }
    public Long getTargetMealRecordId() { return targetMealRecordId; }
    public void setTargetMealRecordId(Long targetMealRecordId) { this.targetMealRecordId = targetMealRecordId; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
