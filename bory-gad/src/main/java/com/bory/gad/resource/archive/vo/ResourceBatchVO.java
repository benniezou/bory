package com.bory.gad.resource.archive.vo;

/** 批量资源批次视图。 */
public class ResourceBatchVO {

    private String id;

    private String resourceId;

    private String batchNo;

    private String totalQty;

    private String availableQty;

    private String assignedQty;

    private String borrowedQty;

    private String maintenanceQty;

    private String scrappedQty;

    private String unitCode;

    private Long versionNo;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public String getTotalQty() { return totalQty; }
    public void setTotalQty(String totalQty) { this.totalQty = totalQty; }
    public String getAvailableQty() { return availableQty; }
    public void setAvailableQty(String availableQty) { this.availableQty = availableQty; }
    public String getAssignedQty() { return assignedQty; }
    public void setAssignedQty(String assignedQty) { this.assignedQty = assignedQty; }
    public String getBorrowedQty() { return borrowedQty; }
    public void setBorrowedQty(String borrowedQty) { this.borrowedQty = borrowedQty; }
    public String getMaintenanceQty() { return maintenanceQty; }
    public void setMaintenanceQty(String maintenanceQty) { this.maintenanceQty = maintenanceQty; }
    public String getScrappedQty() { return scrappedQty; }
    public void setScrappedQty(String scrappedQty) { this.scrappedQty = scrappedQty; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public Long getVersionNo() { return versionNo; }
    public void setVersionNo(Long versionNo) { this.versionNo = versionNo; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
