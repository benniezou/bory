package com.bory.gad.resource.category.dto;

/** 分类模板绑定列表查询条件。 */
public class ResourceCategoryTemplateQuery {

    private Long categoryId;

    private Long templateId;

    /** MANDATORY/DEFAULT/COMPANY */
    private String bindingScope;

    /** ACTIVE/DISABLED */
    private String status;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public String getBindingScope() { return bindingScope; }
    public void setBindingScope(String bindingScope) { this.bindingScope = bindingScope; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
