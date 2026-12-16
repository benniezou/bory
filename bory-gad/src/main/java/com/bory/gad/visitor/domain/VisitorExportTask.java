package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客导出任务（表 gad_visitor_export_task，05.12）。
 *
 * <p>禁止导出证件号明文（无例外）：字段走白名单，手机号仅掩码；
 * result_snapshot 为脱敏结果快照，到期（expires_at）后按 EXPIRED 处理并清空快照。
 * 表无 version_no / del_flag / created_by / updated_by。
 */
@TableName("gad_visitor_export_task")
public class VisitorExportTask implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_PENDING = "PENDING";

    public static final String STATUS_PROCESSING = "PROCESSING";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_FAILED = "FAILED";

    public static final String STATUS_EXPIRED = "EXPIRED";

    public static final String EXPORT_TYPE_VISITOR = "VISITOR";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_EXPORT_TASK";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("export_no")
    private String exportNo;

    @TableField("export_type")
    private String exportType;

    @TableField("query_snapshot")
    private String querySnapshot;

    @TableField("field_snapshot")
    private String fieldSnapshot;

    @TableField("masking_config")
    private String maskingConfig;

    @TableField("export_status")
    private String exportStatus;

    @TableField("requested_by")
    private Long requestedBy;

    @TableField("requested_at")
    private LocalDateTime requestedAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("file_relation_id")
    private Long fileRelationId;

    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @TableField("failure_reason")
    private String failureReason;

    @TableField("result_row_count")
    private Integer resultRowCount;

    @TableField("result_snapshot")
    private String resultSnapshot;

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

    public String getExportNo() {
        return exportNo;
    }

    public void setExportNo(String exportNo) {
        this.exportNo = exportNo;
    }

    public String getExportType() {
        return exportType;
    }

    public void setExportType(String exportType) {
        this.exportType = exportType;
    }

    public String getQuerySnapshot() {
        return querySnapshot;
    }

    public void setQuerySnapshot(String querySnapshot) {
        this.querySnapshot = querySnapshot;
    }

    public String getFieldSnapshot() {
        return fieldSnapshot;
    }

    public void setFieldSnapshot(String fieldSnapshot) {
        this.fieldSnapshot = fieldSnapshot;
    }

    public String getMaskingConfig() {
        return maskingConfig;
    }

    public void setMaskingConfig(String maskingConfig) {
        this.maskingConfig = maskingConfig;
    }

    public String getExportStatus() {
        return exportStatus;
    }

    public void setExportStatus(String exportStatus) {
        this.exportStatus = exportStatus;
    }

    public Long getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(Long requestedBy) {
        this.requestedBy = requestedBy;
    }

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public Long getFileRelationId() {
        return fileRelationId;
    }

    public void setFileRelationId(Long fileRelationId) {
        this.fileRelationId = fileRelationId;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Integer getResultRowCount() {
        return resultRowCount;
    }

    public void setResultRowCount(Integer resultRowCount) {
        this.resultRowCount = resultRowCount;
    }

    public String getResultSnapshot() {
        return resultSnapshot;
    }

    public void setResultSnapshot(String resultSnapshot) {
        this.resultSnapshot = resultSnapshot;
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
