package com.bory.gad.report.snapshot.dto;

/** 统计快照明细分页查询条件。companyId 必填。 */
public class ReportSnapshotDataQuery {

    private Long companyId;
    private Long snapshotBatchId;
    private String dimensionKey;
    private String currencyCode;
    private Integer pageNum;
    private Integer pageSize;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getSnapshotBatchId() {
        return snapshotBatchId;
    }

    public void setSnapshotBatchId(Long snapshotBatchId) {
        this.snapshotBatchId = snapshotBatchId;
    }

    public String getDimensionKey() {
        return dimensionKey;
    }

    public void setDimensionKey(String dimensionKey) {
        this.dimensionKey = dimensionKey;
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
