package com.bory.gad.report.catalog.dto;

/** 报表数据集字段新增/修改请求（字段白名单仅在所属数据集 DRAFT 时可编辑）。 */
public class ReportDatasetFieldUpsertRequest {

    private Long id;

    private Long companyId;

    private Long datasetId;

    private String fieldCode;

    private String fieldName;

    private String sourceField;

    /** STRING/INTEGER/DECIMAL/DATE/DATETIME/BOOLEAN */
    private String fieldType;

    /** DIMENSION/MEASURE/FILTER */
    private String fieldRole;

    /** SUM/COUNT/AVG/MAX/MIN/NONE */
    private String aggregationType;

    private Integer isFilterable;

    private Integer isSortable;

    private Integer isExportable;

    private Integer isSensitive;

    /** isSensitive=1 时必填 */
    private String maskRule;

    private Integer sortOrder;

    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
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
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
