package com.bory.gad.report.catalog.dto;

/** 报表分类新增/修改请求。scopeType=GROUP 时 company_id 为空（集团公共分类），COMPANY 时必须指定公司。 */
public class ReportCategoryUpsertRequest {

    private Long id;

    /** GROUP/COMPANY；不传时按 companyId 是否为空推断。 */
    private String scopeType;

    private Long companyId;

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
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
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
