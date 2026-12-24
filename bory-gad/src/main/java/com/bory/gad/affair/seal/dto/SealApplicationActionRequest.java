package com.bory.gad.affair.seal.dto;

/** 用印申请动作/实际用印写入请求（登记、开始用印、完成用印、取消、独立维护共用）。 */
public class SealApplicationActionRequest {

    private String reason;

    private String remark;

    /** 独立用印记录创建时必填 */
    private Long applicationId;

    private java.time.LocalDateTime usageTime;

    private Long operatorEmployeeId;

    private Long witnessEmployeeId;

    private Integer actualDocumentCount;

    /** SUCCESS/INCOMPLETE/FAILED/OTHER */
    private String usageResult;

    /** 新上传临时用印附件文件ID */
    private Long usageFileId;

    /** 是否移除已有用印附件 */
    private Boolean removeUsageFile;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public java.time.LocalDateTime getUsageTime() { return usageTime; }
    public void setUsageTime(java.time.LocalDateTime usageTime) { this.usageTime = usageTime; }
    public Long getOperatorEmployeeId() { return operatorEmployeeId; }
    public void setOperatorEmployeeId(Long operatorEmployeeId) { this.operatorEmployeeId = operatorEmployeeId; }
    public Long getWitnessEmployeeId() { return witnessEmployeeId; }
    public void setWitnessEmployeeId(Long witnessEmployeeId) { this.witnessEmployeeId = witnessEmployeeId; }
    public Integer getActualDocumentCount() { return actualDocumentCount; }
    public void setActualDocumentCount(Integer actualDocumentCount) { this.actualDocumentCount = actualDocumentCount; }
    public String getUsageResult() { return usageResult; }
    public void setUsageResult(String usageResult) { this.usageResult = usageResult; }
    public Long getUsageFileId() { return usageFileId; }
    public void setUsageFileId(Long usageFileId) { this.usageFileId = usageFileId; }
    public Boolean getRemoveUsageFile() { return removeUsageFile; }
    public void setRemoveUsageFile(Boolean removeUsageFile) { this.removeUsageFile = removeUsageFile; }
}
