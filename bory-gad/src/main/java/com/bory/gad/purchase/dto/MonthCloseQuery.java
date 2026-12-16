package com.bory.gad.purchase.dto;

/** 月度结账批次查询条件。 */
public class MonthCloseQuery {

    private Long companyId;

    private String periodKey;

    /** 审批态：DRAFT / SUBMITTED / REVIEWED / REJECTED。 */
    private String status;

    /** 批次生命周期：PROVISIONAL / FINAL / SUPERSEDED / CANCELLED。 */
    private String closeState;

    private String batchType;

    /** 1 含历史批次（被取代、已取消），默认只出当前有效批次。 */
    private Integer includeHistory;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCloseState() { return closeState; }
    public void setCloseState(String closeState) { this.closeState = closeState; }
    public String getBatchType() { return batchType; }
    public void setBatchType(String batchType) { this.batchType = batchType; }
    public Integer getIncludeHistory() { return includeHistory; }
    public void setIncludeHistory(Integer includeHistory) { this.includeHistory = includeHistory; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
