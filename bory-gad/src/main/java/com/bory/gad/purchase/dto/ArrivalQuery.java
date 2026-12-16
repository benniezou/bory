package com.bory.gad.purchase.dto;

/** 到货登记列表查询条件（GAD-02.1.6 §7）。 */
public class ArrivalQuery {

    private Long companyId;

    /** 匹配到货单号/供应商名称 */
    private String keyword;

    private Long taskId;

    private Long executionId;

    private Long requestId;

    /** REGISTERED/PARTIAL_ACCEPTED/ACCEPTED/REJECTED/CANCELLED */
    private String status;

    /** yyyy-MM-dd */
    private String arrivalDateFrom;

    /** yyyy-MM-dd */
    private String arrivalDateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getArrivalDateFrom() { return arrivalDateFrom; }
    public void setArrivalDateFrom(String arrivalDateFrom) { this.arrivalDateFrom = arrivalDateFrom; }
    public String getArrivalDateTo() { return arrivalDateTo; }
    public void setArrivalDateTo(String arrivalDateTo) { this.arrivalDateTo = arrivalDateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
