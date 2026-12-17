package com.bory.gad.expense.budget.dto;

import java.time.LocalDate;

/** 预算流水分页查询条件。 */
public class ExpenseBudgetTransactionQuery {

    private Long companyId;
    private Long budgetId;
    private String transactionType;
    private String sourceBusinessType;
    private Long sourceBusinessId;
    private String keyword;
    private LocalDate transactionDateFrom;
    private LocalDate transactionDateTo;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBudgetId() { return budgetId; }
    public void setBudgetId(Long budgetId) { this.budgetId = budgetId; }
    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDate getTransactionDateFrom() { return transactionDateFrom; }
    public void setTransactionDateFrom(LocalDate transactionDateFrom) { this.transactionDateFrom = transactionDateFrom; }
    public LocalDate getTransactionDateTo() { return transactionDateTo; }
    public void setTransactionDateTo(LocalDate transactionDateTo) { this.transactionDateTo = transactionDateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
