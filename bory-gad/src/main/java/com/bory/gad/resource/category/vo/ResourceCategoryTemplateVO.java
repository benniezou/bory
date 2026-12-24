package com.bory.gad.resource.category.vo;

/** 分类模板绑定视图。 */
public class ResourceCategoryTemplateVO {

    private String id;

    private String categoryId;

    private String templateId;

    private String bindingScope;

    private Integer sortOrder;

    private String effectiveFrom;

    private String effectiveTo;

    private String status;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public String getBindingScope() { return bindingScope; }
    public void setBindingScope(String bindingScope) { this.bindingScope = bindingScope; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
