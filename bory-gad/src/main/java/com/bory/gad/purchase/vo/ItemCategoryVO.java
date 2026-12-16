package com.bory.gad.purchase.vo;

import java.util.ArrayList;
import java.util.List;

/** 分类树节点，ID 一律字符串输出。 */
public class ItemCategoryVO {

    private String id;

    private String companyId;

    private String parentId;

    private String categoryCode;

    private String categoryName;

    private String categoryPath;

    private Integer level;

    private Integer sortOrder;

    private String description;

    private String status;

    private Integer version;

    private long itemCount;

    private List<ItemCategoryVO> children = new ArrayList<>();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getCategoryPath() { return categoryPath; }
    public void setCategoryPath(String categoryPath) { this.categoryPath = categoryPath; }
    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public long getItemCount() { return itemCount; }
    public void setItemCount(long itemCount) { this.itemCount = itemCount; }
    public List<ItemCategoryVO> getChildren() { return children; }
    public void setChildren(List<ItemCategoryVO> children) { this.children = children; }
}
