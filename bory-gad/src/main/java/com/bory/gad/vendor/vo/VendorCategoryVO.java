package com.bory.gad.vendor.vo;

/**
 * 分类明细（扁平）。
 *
 * <p>`scopeType` 是**派生值**（companyId 为空即 GROUP），不是库里的列：
 * 前端需要它来决定「这一行能不能改」，但库里只有 company_id。
 *
 * <p>`enabled` 用 Integer 直出（1/0），不转换成 status 字符串：
 * 库里的列就是 0/1，多一层字符串映射会让「前端按字符串判断、后端按数字过滤」出现错配。
 */
public class VendorCategoryVO {

    private String id;

    private String categoryCode;

    private String categoryName;

    private String parentId;

    /** GROUP / COMPANY（由 companyId 派生）。 */
    private String scopeType;

    private String companyId;

    private String categoryPath;

    private Integer categoryLevel;

    private Integer sortOrder;

    private Integer enabled;

    private String enabledDescription;

    private String description;

    private Integer version;

    private String createdAt;

    private String updatedAt;

    public VendorCategoryVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
    }

    public String getScopeType() {
        return scopeType;
    }

    public void setScopeType(String scopeType) {
        this.scopeType = scopeType;
    }

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
        this.companyId = companyId;
    }

    public String getCategoryPath() {
        return categoryPath;
    }

    public void setCategoryPath(String categoryPath) {
        this.categoryPath = categoryPath;
    }

    public Integer getCategoryLevel() {
        return categoryLevel;
    }

    public void setCategoryLevel(Integer categoryLevel) {
        this.categoryLevel = categoryLevel;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    public String getEnabledDescription() {
        return enabledDescription;
    }

    public void setEnabledDescription(String enabledDescription) {
        this.enabledDescription = enabledDescription;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
}
