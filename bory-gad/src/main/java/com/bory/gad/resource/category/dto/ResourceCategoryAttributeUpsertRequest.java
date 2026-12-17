package com.bory.gad.resource.category.dto;

/** 分类专属属性新增/修改请求。 */
public class ResourceCategoryAttributeUpsertRequest {

    private Long id;

    private Long categoryId;

    private String fieldCode;

    private String fieldName;

    private String fieldType;

    private Integer isRequired;

    private Integer isVisible;

    /** 校验配置 JSON */
    private String validationConfig;

    private String defaultValue;

    /** GROUP_MANDATORY/GROUP_DEFAULT/COMPANY_OVERRIDE/CATEGORY_EXTRA/CATEGORY */
    private String priorityLevel;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getFieldCode() { return fieldCode; }
    public void setFieldCode(String fieldCode) { this.fieldCode = fieldCode; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public Integer getIsVisible() { return isVisible; }
    public void setIsVisible(Integer isVisible) { this.isVisible = isVisible; }
    public String getValidationConfig() { return validationConfig; }
    public void setValidationConfig(String validationConfig) { this.validationConfig = validationConfig; }
    public String getDefaultValue() { return defaultValue; }
    public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }
    public String getPriorityLevel() { return priorityLevel; }
    public void setPriorityLevel(String priorityLevel) { this.priorityLevel = priorityLevel; }
}
