package com.bory.gad.meeting.room.vo;

import java.util.List;

/** 会议室分类视图（树形接口会填充 children）。 */
public class MeetingRoomCategoryVO {

    private String id;

    private String companyId;

    /** GROUP（company_id 为空，集团级）/COMPANY */
    private String scopeType;

    private String categoryCode;

    private String categoryName;

    private String parentId;

    private Integer categoryLevel;

    private String description;

    private String status;

    private Integer sortOrder;

    private String createdAt;

    private String updatedAt;

    private List<MeetingRoomCategoryVO> children;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public Integer getCategoryLevel() { return categoryLevel; }
    public void setCategoryLevel(Integer categoryLevel) { this.categoryLevel = categoryLevel; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<MeetingRoomCategoryVO> getChildren() { return children; }
    public void setChildren(List<MeetingRoomCategoryVO> children) { this.children = children; }
}
