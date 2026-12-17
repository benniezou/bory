package com.bory.gad.vehicle.operation.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 公务用车申请列表查询条件。 */
public class VehicleApplicationQuery {

    private Long companyId;

    private Long siteId;

    private Long applicantId;

    private String applicationType;

    private String applicationStatus;

    /** 匹配申请编号/申请人姓名/用车事由 */
    private String keyword;

    /** 计划出发时间起（planned_departure_at） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedDepartureFrom;

    /** 计划出发时间止（planned_departure_at） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedDepartureTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getPlannedDepartureFrom() { return plannedDepartureFrom; }
    public void setPlannedDepartureFrom(LocalDateTime plannedDepartureFrom) { this.plannedDepartureFrom = plannedDepartureFrom; }
    public LocalDateTime getPlannedDepartureTo() { return plannedDepartureTo; }
    public void setPlannedDepartureTo(LocalDateTime plannedDepartureTo) { this.plannedDepartureTo = plannedDepartureTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
