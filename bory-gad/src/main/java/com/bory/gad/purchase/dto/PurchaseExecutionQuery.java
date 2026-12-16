package com.bory.gad.purchase.dto;

/** 采购执行单列表查询条件。 */
public class PurchaseExecutionQuery {

    private Long companyId;

    /** 匹配执行单号 */
    private String keyword;

    private Long taskId;

    private Long requestId;

    private Long supplierId;

    private String executionType;

    private String status;

    private Long executorId;

    /** yyyy-MM-dd */
    private String dateFrom;

    /** yyyy-MM-dd */
    private String dateTo;

    /** 仅看本人经办（后端注入） */
    private Boolean onlyMine;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getExecutionType() { return executionType; }
    public void setExecutionType(String executionType) { this.executionType = executionType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public String getDateFrom() { return dateFrom; }
    public void setDateFrom(String dateFrom) { this.dateFrom = dateFrom; }
    public String getDateTo() { return dateTo; }
    public void setDateTo(String dateTo) { this.dateTo = dateTo; }
    public Boolean getOnlyMine() { return onlyMine; }
    public void setOnlyMine(Boolean onlyMine) { this.onlyMine = onlyMine; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
