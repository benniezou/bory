package com.bory.gad.resource.category.dto;

import java.util.List;

/** 办公资源分类新增/修改请求。 */
public class ResourceCategoryUpsertRequest {

    private Long id;

    private Long parentId;

    private String categoryCode;

    private String categoryName;

    /** 允许管理形态：INDIVIDUAL/BATCH/SHARED */
    private List<String> managementModes;

    private String defaultMode;

    private String description;

    /** GROUP/COMPANY */
    private String scopeType;

    private Long companyId;

    private Integer sortOrder;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public List<String> getManagementModes() { return managementModes; }
    public void setManagementModes(List<String> managementModes) { this.managementModes = managementModes; }
    public String getDefaultMode() { return defaultMode; }
    public void setDefaultMode(String defaultMode) { this.defaultMode = defaultMode; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
