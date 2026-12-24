package com.bory.gad.affair.seal.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 用印申请列表查询条件（V2.1）。 */
public class SealApplicationQuery {

    private String applicationStatus;

    private Long sealId;

    private Long applicantEmployeeId;

    private Long departmentId;

    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime useTimeFrom;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime useTimeTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public Long getApplicantEmployeeId() { return applicantEmployeeId; }
    public void setApplicantEmployeeId(Long applicantEmployeeId) { this.applicantEmployeeId = applicantEmployeeId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getUseTimeFrom() { return useTimeFrom; }
    public void setUseTimeFrom(LocalDateTime useTimeFrom) { this.useTimeFrom = useTimeFrom; }
    public LocalDateTime getUseTimeTo() { return useTimeTo; }
    public void setUseTimeTo(LocalDateTime useTimeTo) { this.useTimeTo = useTimeTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
