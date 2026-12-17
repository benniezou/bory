package com.bory.gad.report.catalog.vo;

/** 报表数据集字段视图。 */
public class ReportDatasetFieldVO {

    private String id;
    private String datasetId;
    private String fieldCode;
    private String fieldName;
    private String sourceField;
    private String fieldType;
    private String fieldRole;
    private String aggregationType;
    private Integer isFilterable;
    private Integer isSortable;
    private Integer isExportable;
    private Integer isSensitive;
    private String maskRule;
    private Integer sortOrder;
    private String fieldStatus;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getDatasetId() { return datasetId; }
    public void setDatasetId(String datasetId) { this.datasetId = datasetId; }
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
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
