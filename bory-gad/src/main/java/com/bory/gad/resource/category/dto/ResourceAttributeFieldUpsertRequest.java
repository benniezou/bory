package com.bory.gad.resource.category.dto;

/** 属性字段新增/修改请求。 */
public class ResourceAttributeFieldUpsertRequest {

    private Long id;

    private Long templateId;

    private String fieldCode;

    private String fieldName;

    /** TEXT/INTEGER/DECIMAL/DATE/DATETIME/BOOLEAN/ENUM/UNIT */
    private String fieldType;

    private String unitCode;

    /** 枚举选项 JSON */
    private String optionConfig;

    /** 校验配置 JSON */
    private String validationConfig;

    private String defaultValue;

    private Integer isRequired;

    private Integer isSearchable;

    private Integer isVisible;

    private Integer sortOrder;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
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
}
