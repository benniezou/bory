package com.bory.gad.visitor.dto;

/** 接待安排列表查询条件（companyId 必传，服务端只做范围收窄不放宽）。 */
public class ReceptionQuery {

    private Long companyId;

    /** 接待单号 / 接待安排关键字 */
    private String keyword;

    private String status;

    private String receptionType;

    private Long receptionEmployeeId;

    /** 计划接待开始时间起 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss */
    private String dateFrom;

    /** 计划接待开始时间止 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss */
    private String dateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReceptionType() { return receptionType; }
    public void setReceptionType(String receptionType) { this.receptionType = receptionType; }
    public Long getReceptionEmployeeId() { return receptionEmployeeId; }
    public void setReceptionEmployeeId(Long receptionEmployeeId) { this.receptionEmployeeId = receptionEmployeeId; }
    public String getDateFrom() { return dateFrom; }
    public void setDateFrom(String dateFrom) { this.dateFrom = dateFrom; }
    public String getDateTo() { return dateTo; }
    public void setDateTo(String dateTo) { this.dateTo = dateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
