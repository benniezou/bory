package com.bory.gad.visitor.dto;

/** 访客异常事件列表查询条件（companyId 必传，服务端只做范围收窄不放宽）。 */
public class VisitorExceptionQuery {

    private Long companyId;

    /** 异常编号 / 异常描述关键字 */
    private String keyword;

    private String exceptionType;

    private String severity;

    private String status;

    /** 发生时间区间 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss */
    private String dateFrom;

    private String dateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDateFrom() { return dateFrom; }
    public void setDateFrom(String dateFrom) { this.dateFrom = dateFrom; }
    public String getDateTo() { return dateTo; }
    public void setDateTo(String dateTo) { this.dateTo = dateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
