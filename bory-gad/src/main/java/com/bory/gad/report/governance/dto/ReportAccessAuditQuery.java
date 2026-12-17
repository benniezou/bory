package com.bory.gad.report.governance.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 报表访问审计分页查询条件。companyId 必填，可查看本公司及集团级（company_id IS NULL）访问审计。 */
public class ReportAccessAuditQuery {

    private Long companyId;
    private Long userId;
    private Long reportId;
    private Long reportRunId;
    private String accessType;
    private String accessResult;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime accessedFrom;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime accessedTo;
    private String keyword;
    private Integer pageNum;
    private Integer pageSize;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getReportId() {
        return reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public Long getReportRunId() {
        return reportRunId;
    }

    public void setReportRunId(Long reportRunId) {
        this.reportRunId = reportRunId;
    }

    public String getAccessType() {
        return accessType;
    }

    public void setAccessType(String accessType) {
        this.accessType = accessType;
    }

    public String getAccessResult() {
        return accessResult;
    }

    public void setAccessResult(String accessResult) {
        this.accessResult = accessResult;
    }

    public LocalDateTime getAccessedFrom() {
        return accessedFrom;
    }

    public void setAccessedFrom(LocalDateTime accessedFrom) {
        this.accessedFrom = accessedFrom;
    }

    public LocalDateTime getAccessedTo() {
        return accessedTo;
    }

    public void setAccessedTo(LocalDateTime accessedTo) {
        this.accessedTo = accessedTo;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getPageNum() {
        return pageNum;
    }

    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}
