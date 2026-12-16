package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;

/** 报废单列表查询条件。 */
public class StockScrapQuery {

    private Long companyId;

    private String status;

    private Long applicantId;

    private String keyword;

    private LocalDateTime beginDate;

    private LocalDateTime endDate;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getBeginDate() { return beginDate; }
    public void setBeginDate(LocalDateTime beginDate) { this.beginDate = beginDate; }
    public LocalDateTime getEndDate() { return endDate; }
    public void setEndDate(LocalDateTime endDate) { this.endDate = endDate; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
