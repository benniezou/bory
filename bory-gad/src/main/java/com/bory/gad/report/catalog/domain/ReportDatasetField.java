package com.bory.gad.report.catalog.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** GAD行政报表数据集字段（gad_report_dataset_field）。 */
@TableName("gad_report_dataset_field")
public class ReportDatasetField {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("field_code")
    private String fieldCode;

    @TableField("field_name")
    private String fieldName;

    @TableField("source_field")
    private String sourceField;

    @TableField("field_type")
    private String fieldType;

    @TableField("field_role")
    private String fieldRole;

    @TableField("aggregation_type")
    private String aggregationType;

    @TableField("is_filterable")
    private Integer isFilterable;

    @TableField("is_sortable")
    private Integer isSortable;

    @TableField("is_exportable")
    private Integer isExportable;

    @TableField("is_sensitive")
    private Integer isSensitive;

    @TableField("mask_rule")
    private String maskRule;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("field_status")
    private String fieldStatus;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }
    public String getFieldCode() { return fieldCode; }
    public void setFieldCode(String fieldCode) { this.fieldCode = fieldCode; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getSourceField() { return sourceField; }
    public void setSourceField(String sourceField) { this.sourceField = sourceField; }
    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }
    public String getFieldRole() { return fieldRole; }
    public void setFieldRole(String fieldRole) { this.fieldRole = fieldRole; }
    public String getAggregationType() { return aggregationType; }
    public void setAggregationType(String aggregationType) { this.aggregationType = aggregationType; }
    public Integer getIsFilterable() { return isFilterable; }
    public void setIsFilterable(Integer isFilterable) { this.isFilterable = isFilterable; }
    public Integer getIsSortable() { return isSortable; }
    public void setIsSortable(Integer isSortable) { this.isSortable = isSortable; }
    public Integer getIsExportable() { return isExportable; }
    public void setIsExportable(Integer isExportable) { this.isExportable = isExportable; }
    public Integer getIsSensitive() { return isSensitive; }
    public void setIsSensitive(Integer isSensitive) { this.isSensitive = isSensitive; }
    public String getMaskRule() { return maskRule; }
    public void setMaskRule(String maskRule) { this.maskRule = maskRule; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getFieldStatus() { return fieldStatus; }
    public void setFieldStatus(String fieldStatus) { this.fieldStatus = fieldStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
