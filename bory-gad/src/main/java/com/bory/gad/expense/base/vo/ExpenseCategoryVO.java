package com.bory.gad.expense.base.vo;

/** 行政费用分类视图。 */
public class ExpenseCategoryVO {

    private String id;
    private String companyId;
    private String categoryCode;
    private String categoryName;
    private String parentId;
    private String categoryPath;
    private String expenseNature;
    private String defaultTaxRate;
    private Integer requiresInvoice;
    private Integer requiresBudget;
    private String status;
    private Integer sortOrder;
    private String remark;
    private String createdBy;
    private String createdAt;
    private String updatedBy;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getCategoryPath() { return categoryPath; }
    public void setCategoryPath(String categoryPath) { this.categoryPath = categoryPath; }
    public String getExpenseNature() { return expenseNature; }
    public void setExpenseNature(String expenseNature) { this.expenseNature = expenseNature; }
    public String getDefaultTaxRate() { return defaultTaxRate; }
    public void setDefaultTaxRate(String defaultTaxRate) { this.defaultTaxRate = defaultTaxRate; }
    public Integer getRequiresInvoice() { return requiresInvoice; }
    public void setRequiresInvoice(Integer requiresInvoice) { this.requiresInvoice = requiresInvoice; }
    public Integer getRequiresBudget() { return requiresBudget; }
    public void setRequiresBudget(Integer requiresBudget) { this.requiresBudget = requiresBudget; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
