package com.bory.gad.dorm.residence.dto;

import java.time.LocalDate;

public class DormApplicationQuery {
    private Long companyId;
    private Long employeeId;
    private Long departmentId;
    private String status;
    private String applicationType;
    private String gender;
    private Long requestedBuildingId;
    private LocalDate requestedCheckinFrom;
    private LocalDate requestedCheckinTo;
    private String keyword;
    private long pageNum;
    private long pageSize;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public Long getRequestedBuildingId() { return requestedBuildingId; }
    public void setRequestedBuildingId(Long requestedBuildingId) { this.requestedBuildingId = requestedBuildingId; }
    public LocalDate getRequestedCheckinFrom() { return requestedCheckinFrom; }
    public void setRequestedCheckinFrom(LocalDate requestedCheckinFrom) { this.requestedCheckinFrom = requestedCheckinFrom; }
    public LocalDate getRequestedCheckinTo() { return requestedCheckinTo; }
    public void setRequestedCheckinTo(LocalDate requestedCheckinTo) { this.requestedCheckinTo = requestedCheckinTo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
