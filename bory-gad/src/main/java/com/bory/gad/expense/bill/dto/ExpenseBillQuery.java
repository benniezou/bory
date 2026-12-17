package com.bory.gad.expense.bill.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 行政费用单分页查询。 */
public class ExpenseBillQuery {

    private Long companyId;
    private String keyword;
    private String expenseType;
    private String expenseStatus;
    private String financeStatus;
    private Long expenseCategoryId;
    private String sourceDomain;
    private String sourceBusinessType;
    private Long sourceBusinessId;
    private String sourceEventId;
    private Long departmentId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expenseDateFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expenseDateTo;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getExpenseType() { return expenseType; }
    public void setExpenseType(String expenseType) { this.expenseType = expenseType; }
    public String getExpenseStatus() { return expenseStatus; }
    public void setExpenseStatus(String expenseStatus) { this.expenseStatus = expenseStatus; }
    public String getFinanceStatus() { return financeStatus; }
    public void setFinanceStatus(String financeStatus) { this.financeStatus = financeStatus; }
    public Long getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(Long expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public LocalDate getExpenseDateFrom() { return expenseDateFrom; }
    public void setExpenseDateFrom(LocalDate expenseDateFrom) { this.expenseDateFrom = expenseDateFrom; }
    public LocalDate getExpenseDateTo() { return expenseDateTo; }
    public void setExpenseDateTo(LocalDate expenseDateTo) { this.expenseDateTo = expenseDateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
