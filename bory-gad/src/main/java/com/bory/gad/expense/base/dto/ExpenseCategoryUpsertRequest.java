package com.bory.gad.expense.base.dto;

import java.math.BigDecimal;

/** 行政费用分类新增/修改请求（category_path 由服务端生成）。 */
public class ExpenseCategoryUpsertRequest {

    private Long companyId;
    private String categoryCode;
    private String categoryName;
    private Long parentId;
    private String expenseNature;
    private BigDecimal defaultTaxRate;
    private Integer requiresInvoice;
    private Integer requiresBudget;
    private String status;
    private Integer sortOrder;
    private String remark;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getExpenseNature() { return expenseNature; }
    public void setExpenseNature(String expenseNature) { this.expenseNature = expenseNature; }
    public BigDecimal getDefaultTaxRate() { return defaultTaxRate; }
    public void setDefaultTaxRate(BigDecimal defaultTaxRate) { this.defaultTaxRate = defaultTaxRate; }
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
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
