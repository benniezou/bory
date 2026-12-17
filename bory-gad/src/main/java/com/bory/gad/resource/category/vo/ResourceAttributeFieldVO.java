package com.bory.gad.resource.category.vo;

/** 属性字段视图。 */
public class ResourceAttributeFieldVO {

    private String id;

    private String templateId;

    private String fieldCode;

    private String fieldName;

    private String fieldType;

    private String unitCode;

    private String optionConfig;

    private String validationConfig;

    private String defaultValue;

    private Integer isRequired;

    private Integer isSearchable;

    private Integer isVisible;

    private Integer sortOrder;

    private String status;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public String getFieldCode() { return fieldCode; }
    public void setFieldCode(String fieldCode) { this.fieldCode = fieldCode; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getOptionConfig() { return optionConfig; }
    public void setOptionConfig(String optionConfig) { this.optionConfig = optionConfig; }
    public String getValidationConfig() { return validationConfig; }
    public void setValidationConfig(String validationConfig) { this.validationConfig = validationConfig; }
    public String getDefaultValue() { return defaultValue; }
    public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public Integer getIsSearchable() { return isSearchable; }
    public void setIsSearchable(Integer isSearchable) { this.isSearchable = isSearchable; }
    public Integer getIsVisible() { return isVisible; }
    public void setIsVisible(Integer isVisible) { this.isVisible = isVisible; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
