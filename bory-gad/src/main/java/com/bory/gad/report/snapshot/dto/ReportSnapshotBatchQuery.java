package com.bory.gad.report.snapshot.dto;

/** 统计快照批次分页查询条件。companyId 必填，可查看本公司及集团级（company_id IS NULL）快照批次。 */
public class ReportSnapshotBatchQuery {

    private Long companyId;
    private String snapshotDomain;
    private String snapshotType;
    private String periodCode;
    private String snapshotStatus;
    private String currencyView;
    private String keyword;
    private Integer pageNum;
    private Integer pageSize;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getSnapshotDomain() {
        return snapshotDomain;
    }

    public void setSnapshotDomain(String snapshotDomain) {
        this.snapshotDomain = snapshotDomain;
    }

    public String getSnapshotType() {
        return snapshotType;
    }

    public void setSnapshotType(String snapshotType) {
        this.snapshotType = snapshotType;
    }

    public String getPeriodCode() {
        return periodCode;
    }

    public void setPeriodCode(String periodCode) {
        this.periodCode = periodCode;
    }

    public String getSnapshotStatus() {
        return snapshotStatus;
    }

    public void setSnapshotStatus(String snapshotStatus) {
        this.snapshotStatus = snapshotStatus;
    }

    public String getCurrencyView() {
        return currencyView;
    }

    public void setCurrencyView(String currencyView) {
        this.currencyView = currencyView;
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
