package com.bory.gad.canteen.meal.vo;

/** 就餐导入批次视图。 */
public class CanteenMealImportBatchVO {

    private String id;
    private String companyId;
    private String batchNo;
    private String canteenId;
    private String sourceSystem;
    private String fileRelationId;
    private String totalCount;
    private String successCount;
    private String failureCount;
    private String batchStatus;
    private String uploadedBy;
    private String uploadedAt;
    private String confirmedBy;
    private String confirmedAt;
    private String completedAt;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public String getCanteenId() { return canteenId; }
    public void setCanteenId(String canteenId) { this.canteenId = canteenId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(String fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getTotalCount() { return totalCount; }
    public void setTotalCount(String totalCount) { this.totalCount = totalCount; }
    public String getSuccessCount() { return successCount; }
    public void setSuccessCount(String successCount) { this.successCount = successCount; }
    public String getFailureCount() { return failureCount; }
    public void setFailureCount(String failureCount) { this.failureCount = failureCount; }
    public String getBatchStatus() { return batchStatus; }
    public void setBatchStatus(String batchStatus) { this.batchStatus = batchStatus; }
    public String getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(String uploadedBy) { this.uploadedBy = uploadedBy; }
    public String getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(String uploadedAt) { this.uploadedAt = uploadedAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
