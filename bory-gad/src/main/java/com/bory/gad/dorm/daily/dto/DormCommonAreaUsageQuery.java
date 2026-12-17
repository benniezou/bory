package com.bory.gad.dorm.daily.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 宿舍公共区域使用记录分页查询。 */
public class DormCommonAreaUsageQuery {

    private Long companyId;
    private Long buildingId;
    private Long locationId;
    private Long applicantEmployeeId;
    private String status;
    private String keyword;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime plannedStartFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime plannedStartTo;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime plannedEndFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime plannedEndTo;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public Long getApplicantEmployeeId() { return applicantEmployeeId; }
    public void setApplicantEmployeeId(Long applicantEmployeeId) { this.applicantEmployeeId = applicantEmployeeId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getPlannedStartFrom() { return plannedStartFrom; }
    public void setPlannedStartFrom(LocalDateTime plannedStartFrom) { this.plannedStartFrom = plannedStartFrom; }
    public LocalDateTime getPlannedStartTo() { return plannedStartTo; }
    public void setPlannedStartTo(LocalDateTime plannedStartTo) { this.plannedStartTo = plannedStartTo; }
    public LocalDateTime getPlannedEndFrom() { return plannedEndFrom; }
    public void setPlannedEndFrom(LocalDateTime plannedEndFrom) { this.plannedEndFrom = plannedEndFrom; }
    public LocalDateTime getPlannedEndTo() { return plannedEndTo; }
    public void setPlannedEndTo(LocalDateTime plannedEndTo) { this.plannedEndTo = plannedEndTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
