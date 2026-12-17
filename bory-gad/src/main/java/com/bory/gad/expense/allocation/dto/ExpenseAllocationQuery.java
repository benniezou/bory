package com.bory.gad.expense.allocation.dto;

import java.time.LocalDate;

/** 费用分摊单分页查询条件。 */
public class ExpenseAllocationQuery {

    private Long companyId;
    private String keyword;
    private String allocationStatus;
    private Long sourceExpenseId;
    private Long ruleId;
    private LocalDate allocationDateFrom;
    private LocalDate allocationDateTo;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getAllocationStatus() { return allocationStatus; }
    public void setAllocationStatus(String allocationStatus) { this.allocationStatus = allocationStatus; }
    public Long getSourceExpenseId() { return sourceExpenseId; }
    public void setSourceExpenseId(Long sourceExpenseId) { this.sourceExpenseId = sourceExpenseId; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public LocalDate getAllocationDateFrom() { return allocationDateFrom; }
    public void setAllocationDateFrom(LocalDate allocationDateFrom) { this.allocationDateFrom = allocationDateFrom; }
    public LocalDate getAllocationDateTo() { return allocationDateTo; }
    public void setAllocationDateTo(LocalDate allocationDateTo) { this.allocationDateTo = allocationDateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
