package com.bory.gad.resource.allocation.vo;

/** 办公资源共享部门视图。 */
public class ResourceAllocationDepartmentVO {

    private String id;

    private String allocationId;

    private String companyId;

    private String deptId;

    private String usageScope;

    private String validFrom;

    private String validTo;

    private String status;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }
    public String getUsageScope() { return usageScope; }
    public void setUsageScope(String usageScope) { this.usageScope = usageScope; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
