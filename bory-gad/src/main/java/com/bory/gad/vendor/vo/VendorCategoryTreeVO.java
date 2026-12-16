package com.bory.gad.vendor.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 分类树节点。
 *
 * <p>树由一次查询 + 内存组装得到（见 `VendorCategoryQueryServiceImpl`），
 * 不做「逐节点查父」。
 *
 * <p>`children` 恒定非 null：前端 `v-for` 不需要判空，空节点也能直接渲染成叶子。
 */
public class VendorCategoryTreeVO {

    private String id;

    private String categoryCode;

    private String categoryName;

    private String parentId;

    /** GROUP / COMPANY（由 companyId 派生）。 */
    private String scopeType;

    private String companyId;

    private Integer enabled;

    private Integer categoryLevel;

    private Integer sortOrder;

    private boolean manageable;

    private List<VendorCategoryTreeVO> children =
            new ArrayList<VendorCategoryTreeVO>();

    public VendorCategoryTreeVO() {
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

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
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

    public boolean isManageable() {
        return manageable;
    }

    public void setManageable(boolean manageable) {
        this.manageable = manageable;
    }

    public List<VendorCategoryTreeVO> getChildren() {
        return children;
    }

    public void setChildren(List<VendorCategoryTreeVO> children) {
        this.children = children == null
                ? new ArrayList<VendorCategoryTreeVO>() : children;
    }
}
