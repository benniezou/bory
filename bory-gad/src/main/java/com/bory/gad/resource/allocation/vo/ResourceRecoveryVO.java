package com.bory.gad.resource.allocation.vo;

/** 办公资源回收记录视图。 */
public class ResourceRecoveryVO {

    private String id;

    private String companyId;

    private String recoveryNo;

    private String resourceId;

    private String allocationId;

    private String recoveryType;

    private String recoveryReason;

    private String recoveryLocationId;

    private String resourceCondition;

    private String status;

    private String recoveredBy;

    private String recoveredAt;

    private String confirmedBy;

    private String confirmedAt;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getRecoveryNo() { return recoveryNo; }
    public void setRecoveryNo(String recoveryNo) { this.recoveryNo = recoveryNo; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public String getRecoveryType() { return recoveryType; }
    public void setRecoveryType(String recoveryType) { this.recoveryType = recoveryType; }
    public String getRecoveryReason() { return recoveryReason; }
    public void setRecoveryReason(String recoveryReason) { this.recoveryReason = recoveryReason; }
    public String getRecoveryLocationId() { return recoveryLocationId; }
    public void setRecoveryLocationId(String recoveryLocationId) { this.recoveryLocationId = recoveryLocationId; }
    public String getResourceCondition() { return resourceCondition; }
    public void setResourceCondition(String resourceCondition) { this.resourceCondition = resourceCondition; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRecoveredBy() { return recoveredBy; }
    public void setRecoveredBy(String recoveredBy) { this.recoveredBy = recoveredBy; }
    public String getRecoveredAt() { return recoveredAt; }
    public void setRecoveredAt(String recoveredAt) { this.recoveredAt = recoveredAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
