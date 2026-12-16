package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;

/** 退库单列表查询条件。 */
public class StockReturnQuery {

    private Long companyId;

    private String status;

    /** 固定看某类退库（本线入口默认 STOCK_RETURN） */
    private String returnType;

    private Long issueId;

    private Long returnerId;

    /** 匹配单号/退库原因 */
    private String keyword;

    private LocalDateTime beginDate;

    private LocalDateTime endDate;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReturnType() { return returnType; }
    public void setReturnType(String returnType) { this.returnType = returnType; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public Long getReturnerId() { return returnerId; }
    public void setReturnerId(Long returnerId) { this.returnerId = returnerId; }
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
