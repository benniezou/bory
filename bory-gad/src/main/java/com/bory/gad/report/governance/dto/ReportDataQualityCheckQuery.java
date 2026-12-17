package com.bory.gad.report.governance.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 报表数据质量检查分页查询条件。companyId 必填，可查看本公司及集团级（company_id IS NULL）检查记录。 */
public class ReportDataQualityCheckQuery {

    private Long companyId;
    private String sourceDomain;
    private Long datasetId;
    private String checkType;
    private String checkResult;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkedFrom;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkedTo;
    private String keyword;
    private Integer pageNum;
    private Integer pageSize;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getSourceDomain() {
        return sourceDomain;
    }

    public void setSourceDomain(String sourceDomain) {
        this.sourceDomain = sourceDomain;
    }

    public Long getDatasetId() {
        return datasetId;
    }

    public void setDatasetId(Long datasetId) {
        this.datasetId = datasetId;
    }

    public String getCheckType() {
        return checkType;
    }

    public void setCheckType(String checkType) {
        this.checkType = checkType;
    }

    public String getCheckResult() {
        return checkResult;
    }

    public void setCheckResult(String checkResult) {
        this.checkResult = checkResult;
    }

    public LocalDateTime getCheckedFrom() {
        return checkedFrom;
    }

    public void setCheckedFrom(LocalDateTime checkedFrom) {
        this.checkedFrom = checkedFrom;
    }

    public LocalDateTime getCheckedTo() {
        return checkedTo;
    }

    public void setCheckedTo(LocalDateTime checkedTo) {
        this.checkedTo = checkedTo;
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
