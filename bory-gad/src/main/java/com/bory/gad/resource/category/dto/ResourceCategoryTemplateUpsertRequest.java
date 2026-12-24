package com.bory.gad.resource.category.dto;

import java.time.LocalDateTime;

/** 分类模板绑定新增/修改请求。 */
public class ResourceCategoryTemplateUpsertRequest {

    private Long id;

    private Long categoryId;

    private Long templateId;

    /** MANDATORY/DEFAULT/COMPANY */
    private String bindingScope;

    private Integer sortOrder;

    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveTo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public String getBindingScope() { return bindingScope; }
    public void setBindingScope(String bindingScope) { this.bindingScope = bindingScope; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDateTime effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDateTime getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDateTime effectiveTo) { this.effectiveTo = effectiveTo; }
}
