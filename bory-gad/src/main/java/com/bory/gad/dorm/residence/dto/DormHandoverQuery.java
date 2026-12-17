package com.bory.gad.dorm.residence.dto;

public class DormHandoverQuery {
    private Long companyId;
    private Long allocationId;
    private Long employeeId;
    private Integer employeeConfirmed;
    private String keyword;
    private long pageNum;
    private long pageSize;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Integer getEmployeeConfirmed() { return employeeConfirmed; }
    public void setEmployeeConfirmed(Integer employeeConfirmed) { this.employeeConfirmed = employeeConfirmed; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
