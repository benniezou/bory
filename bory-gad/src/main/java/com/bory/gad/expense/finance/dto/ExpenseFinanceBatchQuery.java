package com.bory.gad.expense.finance.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 财务交接批次分页查询条件。 */
public class ExpenseFinanceBatchQuery {

    private Long companyId;
    private String keyword;
    private String batchStatus;
    private String accountingPeriod;
    private String currencyCode;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate batchDateFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate batchDateTo;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getBatchStatus() { return batchStatus; }
    public void setBatchStatus(String batchStatus) { this.batchStatus = batchStatus; }
    public String getAccountingPeriod() { return accountingPeriod; }
    public void setAccountingPeriod(String accountingPeriod) { this.accountingPeriod = accountingPeriod; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getBatchDateFrom() { return batchDateFrom; }
    public void setBatchDateFrom(LocalDate batchDateFrom) { this.batchDateFrom = batchDateFrom; }
    public LocalDate getBatchDateTo() { return batchDateTo; }
    public void setBatchDateTo(LocalDate batchDateTo) { this.batchDateTo = batchDateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
