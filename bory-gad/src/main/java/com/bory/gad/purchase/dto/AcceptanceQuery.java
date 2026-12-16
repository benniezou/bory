package com.bory.gad.purchase.dto;

/** 验收单列表查询条件（GAD-02.1.6 §7）。 */
public class AcceptanceQuery {

    private Long companyId;

    /** 匹配验收单号 */
    private String keyword;

    private Long arrivalId;

    private Long taskId;

    private Long requestId;

    /** DRAFT/SUBMITTED/ACCEPTED/REJECTED/CANCELLED */
    private String status;

    /** NOT_INBOUND/PARTIAL/COMPLETED */
    private String inboundStatus;

    /** yyyy-MM-dd */
    private String receiptDateFrom;

    /** yyyy-MM-dd */
    private String receiptDateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getArrivalId() { return arrivalId; }
    public void setArrivalId(Long arrivalId) { this.arrivalId = arrivalId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getInboundStatus() { return inboundStatus; }
    public void setInboundStatus(String inboundStatus) { this.inboundStatus = inboundStatus; }
    public String getReceiptDateFrom() { return receiptDateFrom; }
    public void setReceiptDateFrom(String receiptDateFrom) { this.receiptDateFrom = receiptDateFrom; }
    public String getReceiptDateTo() { return receiptDateTo; }
    public void setReceiptDateTo(String receiptDateTo) { this.receiptDateTo = receiptDateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
