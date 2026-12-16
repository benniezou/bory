package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客导入明细（表 gad_visitor_import_line）。
 *
 * <p>一行原始上传记录对应一条明细：预检阶段判定 VALID / INVALID，
 * 确认导入后 VALID 行置 IMPORTED 并回填 target_visitor_id。
 * 表无 version_no / del_flag / created_by / updated_by。
 */
@TableName("gad_visitor_import_line")
public class VisitorImportLine implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_PENDING = "PENDING";

    public static final String STATUS_VALID = "VALID";

    public static final String STATUS_INVALID = "INVALID";

    public static final String STATUS_IMPORTED = "IMPORTED";

    public static final String STATUS_SKIPPED = "SKIPPED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("batch_id")
    private Long batchId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("source_key")
    private String sourceKey;

    @TableField("source_snapshot")
    private String sourceSnapshot;

    @TableField("normalized_snapshot")
    private String normalizedSnapshot;

    @TableField("target_visitor_id")
    private Long targetVisitorId;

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

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getBatchId() {
        return batchId;
    }

    public void setBatchId(Long batchId) {
        this.batchId = batchId;
    }

    public Integer getLineNo() {
        return lineNo;
    }

    public void setLineNo(Integer lineNo) {
        this.lineNo = lineNo;
    }

    public String getSourceKey() {
        return sourceKey;
    }

    public void setSourceKey(String sourceKey) {
        this.sourceKey = sourceKey;
    }

    public String getSourceSnapshot() {
        return sourceSnapshot;
    }

    public void setSourceSnapshot(String sourceSnapshot) {
        this.sourceSnapshot = sourceSnapshot;
    }

    public String getNormalizedSnapshot() {
        return normalizedSnapshot;
    }

    public void setNormalizedSnapshot(String normalizedSnapshot) {
        this.normalizedSnapshot = normalizedSnapshot;
    }

    public Long getTargetVisitorId() {
        return targetVisitorId;
    }

    public void setTargetVisitorId(Long targetVisitorId) {
        this.targetVisitorId = targetVisitorId;
    }

    public String getLineStatus() {
        return lineStatus;
    }

    public void setLineStatus(String lineStatus) {
        this.lineStatus = lineStatus;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
