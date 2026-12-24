package com.bory.gad.report.catalog.dto;

/** 报表分类新增/修改请求。归属范围统一归一为 GROUP。 */
public class ReportCategoryUpsertRequest {

    private Long id;

    /** 兼容入参 GROUP/COMPANY，最终统一归一为 GROUP。 */
    private String scopeType;


    private String categoryCode;

    private String categoryName;

    /** 父分类ID；为空或 0 表示根分类。 */
    private Long parentId;

    private Integer sortOrder;

    private String remark;

    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
