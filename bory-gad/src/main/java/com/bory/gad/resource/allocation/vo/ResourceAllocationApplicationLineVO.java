package com.bory.gad.resource.allocation.vo;

/** 办公资源分配申请明细视图。 */
public class ResourceAllocationApplicationLineVO {

    private String id;

    private String applicationId;

    private Integer lineNo;

    private String resourceId;

    private String managementMode;

    private String requestedQty;

    private String approvedQty;

    private String resourceCodeSnapshot;

    private String resourceNameSnapshot;

    private String categoryId;

    private String currentStatusSnapshot;

    private String currentLocationSnapshot;

    private String lineStatus;

    private String remark;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getManagementMode() { return managementMode; }
    public void setManagementMode(String managementMode) { this.managementMode = managementMode; }
    public String getRequestedQty() { return requestedQty; }
    public void setRequestedQty(String requestedQty) { this.requestedQty = requestedQty; }
    public String getApprovedQty() { return approvedQty; }
    public void setApprovedQty(String approvedQty) { this.approvedQty = approvedQty; }
    public String getResourceCodeSnapshot() { return resourceCodeSnapshot; }
    public void setResourceCodeSnapshot(String resourceCodeSnapshot) { this.resourceCodeSnapshot = resourceCodeSnapshot; }
    public String getResourceNameSnapshot() { return resourceNameSnapshot; }
    public void setResourceNameSnapshot(String resourceNameSnapshot) { this.resourceNameSnapshot = resourceNameSnapshot; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getCurrentStatusSnapshot() { return currentStatusSnapshot; }
    public void setCurrentStatusSnapshot(String currentStatusSnapshot) { this.currentStatusSnapshot = currentStatusSnapshot; }
    public String getCurrentLocationSnapshot() { return currentLocationSnapshot; }
    public void setCurrentLocationSnapshot(String currentLocationSnapshot) { this.currentLocationSnapshot = currentLocationSnapshot; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
