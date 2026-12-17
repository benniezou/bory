package com.bory.gad.resource.exchange.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD办公资源导出任务（gad_resource_export_task）。
 */
@TableName("gad_resource_export_task")
public class ResourceExportTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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

    @TableField("field_config")
    private String fieldConfig;

    @TableField("permission_snapshot")
    private String permissionSnapshot;

    @TableField("mask_config")
    private String maskConfig;

    @TableField("status")
    private String status;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("requested_at")
    private LocalDateTime requestedAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("file_relation_id")
    private Long fileRelationId;

    @TableField("expire_at")
    private LocalDateTime expireAt;

    @TableField("total_rows")
    private Integer totalRows;

    @TableField("error_message")
    private String errorMessage;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExportNo() { return exportNo; }
    public void setExportNo(String exportNo) { this.exportNo = exportNo; }
    public String getExportType() { return exportType; }
    public void setExportType(String exportType) { this.exportType = exportType; }
    public String getQuerySnapshot() { return querySnapshot; }
    public void setQuerySnapshot(String querySnapshot) { this.querySnapshot = querySnapshot; }
    public String getFieldConfig() { return fieldConfig; }
    public void setFieldConfig(String fieldConfig) { this.fieldConfig = fieldConfig; }
    public String getPermissionSnapshot() { return permissionSnapshot; }
    public void setPermissionSnapshot(String permissionSnapshot) { this.permissionSnapshot = permissionSnapshot; }
    public String getMaskConfig() { return maskConfig; }
    public void setMaskConfig(String maskConfig) { this.maskConfig = maskConfig; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public Integer getTotalRows() { return totalRows; }
    public void setTotalRows(Integer totalRows) { this.totalRows = totalRows; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
