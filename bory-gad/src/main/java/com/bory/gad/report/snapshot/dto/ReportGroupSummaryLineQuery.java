package com.bory.gad.report.snapshot.dto;

/** 集团汇总明细分页查询条件。companyId 必填。 */
public class ReportGroupSummaryLineQuery {

    private Long companyId;
    private Long summaryBatchId;
    private String currencyCode;
    private Integer pageNum;
    private Integer pageSize;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getSummaryBatchId() {
        return summaryBatchId;
    }

    public void setSummaryBatchId(Long summaryBatchId) {
        this.summaryBatchId = summaryBatchId;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public Integer getPageNum() {
        return pageNum;
    }

    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}
