package com.bory.gad.affair.service.dto;

import java.time.LocalDateTime;

/** 行政服务申请列表查询条件。 */
public class ServiceRequestQuery {

    private Long companyId;

    private String requestStatus;

    private Long serviceItemId;

    private Long applicantId;

    private String priority;

    /** 匹配申请单号/申请标题 */
    private String keyword;

    private LocalDateTime requestedFrom;

    private LocalDateTime requestedTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRequestStatus() { return requestStatus; }
    public void setRequestStatus(String requestStatus) { this.requestStatus = requestStatus; }
    public Long getServiceItemId() { return serviceItemId; }
    public void setServiceItemId(Long serviceItemId) { this.serviceItemId = serviceItemId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getRequestedFrom() { return requestedFrom; }
    public void setRequestedFrom(LocalDateTime requestedFrom) { this.requestedFrom = requestedFrom; }
    public LocalDateTime getRequestedTo() { return requestedTo; }
    public void setRequestedTo(LocalDateTime requestedTo) { this.requestedTo = requestedTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
