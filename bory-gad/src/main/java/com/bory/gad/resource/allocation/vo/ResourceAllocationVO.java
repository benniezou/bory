package com.bory.gad.resource.allocation.vo;

import java.util.List;

/** 办公资源正式分配关系视图。 */
public class ResourceAllocationVO {

    private String id;

    private String companyId;

    private String allocationNo;

    private String resourceId;

    private String applicationId;

    private String applicationLineId;

    private String allocationType;

    private String targetType;

    private String targetDeptId;

    private String targetEmployeeId;

    private String targetLocationId;

    private String allocatedQty;

    private String validFrom;

    private String validTo;

    private String status;

    private String managerDeptId;

    private String managerEmployeeId;

    private String confirmedBy;

    private String confirmedAt;

    private String endedBy;

    private String endedAt;

    private String endReason;

    private String createdAt;

    /** 共享部门列表（仅详情返回） */
    private List<ResourceAllocationDepartmentVO> departments;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getAllocationNo() { return allocationNo; }
    public void setAllocationNo(String allocationNo) { this.allocationNo = allocationNo; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public String getApplicationLineId() { return applicationLineId; }
    public void setApplicationLineId(String applicationLineId) { this.applicationLineId = applicationLineId; }
    public String getAllocationType() { return allocationType; }
    public void setAllocationType(String allocationType) { this.allocationType = allocationType; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getTargetDeptId() { return targetDeptId; }
    public void setTargetDeptId(String targetDeptId) { this.targetDeptId = targetDeptId; }
    public String getTargetEmployeeId() { return targetEmployeeId; }
    public void setTargetEmployeeId(String targetEmployeeId) { this.targetEmployeeId = targetEmployeeId; }
    public String getTargetLocationId() { return targetLocationId; }
    public void setTargetLocationId(String targetLocationId) { this.targetLocationId = targetLocationId; }
    public String getAllocatedQty() { return allocatedQty; }
    public void setAllocatedQty(String allocatedQty) { this.allocatedQty = allocatedQty; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getManagerDeptId() { return managerDeptId; }
    public void setManagerDeptId(String managerDeptId) { this.managerDeptId = managerDeptId; }
    public String getManagerEmployeeId() { return managerEmployeeId; }
    public void setManagerEmployeeId(String managerEmployeeId) { this.managerEmployeeId = managerEmployeeId; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getEndedBy() { return endedBy; }
    public void setEndedBy(String endedBy) { this.endedBy = endedBy; }
    public String getEndedAt() { return endedAt; }
    public void setEndedAt(String endedAt) { this.endedAt = endedAt; }
    public String getEndReason() { return endReason; }
    public void setEndReason(String endReason) { this.endReason = endReason; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<ResourceAllocationDepartmentVO> getDepartments() { return departments; }
    public void setDepartments(List<ResourceAllocationDepartmentVO> departments) { this.departments = departments; }
}
