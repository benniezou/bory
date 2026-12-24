package com.bory.gad.affair.seal.vo;

/** 实际用印记录视图（V2.1）。 */
public class SealUsageRecordVO {

    private String id;

    private String usageNo;

    private String applicationId;

    private String applicationNo;

    private String sealId;

    private String sealCode;

    private String sealName;

    private String usageTime;

    private String operatorEmployeeId;

    private String witnessEmployeeId;

    private Integer actualDocumentCount;

    private String usageResult;

    private String usageStatus;

    private String usageFileRelationId;

    private SealFileVO usageFile;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsageNo() { return usageNo; }
    public void setUsageNo(String usageNo) { this.usageNo = usageNo; }
    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public String getSealId() { return sealId; }
    public void setSealId(String sealId) { this.sealId = sealId; }
    public String getSealCode() { return sealCode; }
    public void setSealCode(String sealCode) { this.sealCode = sealCode; }
    public String getSealName() { return sealName; }
    public void setSealName(String sealName) { this.sealName = sealName; }
    public String getUsageTime() { return usageTime; }
    public void setUsageTime(String usageTime) { this.usageTime = usageTime; }
    public String getOperatorEmployeeId() { return operatorEmployeeId; }
    public void setOperatorEmployeeId(String operatorEmployeeId) { this.operatorEmployeeId = operatorEmployeeId; }
    public String getWitnessEmployeeId() { return witnessEmployeeId; }
    public void setWitnessEmployeeId(String witnessEmployeeId) { this.witnessEmployeeId = witnessEmployeeId; }
    public Integer getActualDocumentCount() { return actualDocumentCount; }
    public void setActualDocumentCount(Integer actualDocumentCount) { this.actualDocumentCount = actualDocumentCount; }
    public String getUsageResult() { return usageResult; }
    public void setUsageResult(String usageResult) { this.usageResult = usageResult; }
    public String getUsageStatus() { return usageStatus; }
    public void setUsageStatus(String usageStatus) { this.usageStatus = usageStatus; }
    public String getUsageFileRelationId() { return usageFileRelationId; }
    public void setUsageFileRelationId(String usageFileRelationId) { this.usageFileRelationId = usageFileRelationId; }
    public SealFileVO getUsageFile() { return usageFile; }
    public void setUsageFile(SealFileVO usageFile) { this.usageFile = usageFile; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
