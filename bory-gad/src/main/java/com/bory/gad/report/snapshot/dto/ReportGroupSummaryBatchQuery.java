package com.bory.gad.report.snapshot.dto;

/** 集团报表汇总批次分页查询条件（集团级查询，无公司参数）。 */
public class ReportGroupSummaryBatchQuery {

    private Long reportId;
    private String periodCode;
    private String summaryMode;
    private String summaryStatus;
    private String keyword;
    private Integer pageNum;
    private Integer pageSize;

    public Long getReportId() {
        return reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public String getPeriodCode() {
        return periodCode;
    }

    public void setPeriodCode(String periodCode) {
        this.periodCode = periodCode;
    }

    public String getSummaryMode() {
        return summaryMode;
    }

    public void setSummaryMode(String summaryMode) {
        this.summaryMode = summaryMode;
    }

    public String getSummaryStatus() {
        return summaryStatus;
    }

    public void setSummaryStatus(String summaryStatus) {
        this.summaryStatus = summaryStatus;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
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
