package com.bory.gad.affair.seal.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 用印申请列表查询条件。 */
public class SealApplicationQuery {

    private Long companyId;

    private String applicationStatus;

    private Long sealId;

    private Long applicantId;

    /** 匹配申请编号/用印文件名称 */
    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedUseAtFrom;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedUseAtTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getExpectedUseAtFrom() { return expectedUseAtFrom; }
    public void setExpectedUseAtFrom(LocalDateTime expectedUseAtFrom) { this.expectedUseAtFrom = expectedUseAtFrom; }
    public LocalDateTime getExpectedUseAtTo() { return expectedUseAtTo; }
    public void setExpectedUseAtTo(LocalDateTime expectedUseAtTo) { this.expectedUseAtTo = expectedUseAtTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
