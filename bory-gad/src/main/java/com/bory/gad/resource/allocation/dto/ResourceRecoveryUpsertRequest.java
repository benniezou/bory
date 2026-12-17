package com.bory.gad.resource.allocation.dto;

/** 办公资源回收记录新增/修改请求（gad_resource_recovery）。 */
public class ResourceRecoveryUpsertRequest {

    private Long companyId;

    private Long resourceId;

    private Long allocationId;

    /** VOLUNTARY/EXPIRED/REASSIGN/EMPLOYEE_EXIT/OTHER */
    private String recoveryType;

    private String recoveryReason;

    private Long recoveryLocationId;

    private String resourceCondition;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public String getRecoveryType() { return recoveryType; }
    public void setRecoveryType(String recoveryType) { this.recoveryType = recoveryType; }
    public String getRecoveryReason() { return recoveryReason; }
    public void setRecoveryReason(String recoveryReason) { this.recoveryReason = recoveryReason; }
    public Long getRecoveryLocationId() { return recoveryLocationId; }
    public void setRecoveryLocationId(Long recoveryLocationId) { this.recoveryLocationId = recoveryLocationId; }
    public String getResourceCondition() { return resourceCondition; }
    public void setResourceCondition(String resourceCondition) { this.resourceCondition = resourceCondition; }
}
