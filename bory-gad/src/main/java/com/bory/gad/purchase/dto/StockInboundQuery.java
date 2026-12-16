package com.bory.gad.purchase.dto;

/** 入库单查询条件（GAD-02.1.7 §11，只读侧使用）。 */
public class StockInboundQuery {

    private Long companyId;

    /** 匹配入库单号 */
    private String keyword;

    private Long receiptId;

    private Long taskId;

    private Long requestId;

    /** DRAFT/CONFIRMED/CANCELLED/REVERSED */
    private String status;

    /** NOT_REQUIRED/PENDING/APPROVED/REJECTED */
    private String reviewStatus;

    /** yyyy-MM-dd */
    private String inboundDateFrom;

    /** yyyy-MM-dd */
    private String inboundDateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getInboundDateFrom() { return inboundDateFrom; }
    public void setInboundDateFrom(String inboundDateFrom) { this.inboundDateFrom = inboundDateFrom; }
    public String getInboundDateTo() { return inboundDateTo; }
    public void setInboundDateTo(String inboundDateTo) { this.inboundDateTo = inboundDateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
