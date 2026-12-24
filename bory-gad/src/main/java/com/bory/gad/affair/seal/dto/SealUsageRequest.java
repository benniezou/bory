package com.bory.gad.affair.seal.dto;

import java.time.LocalDateTime;

/** 实际用印记录写入请求（开始/完成/独立维护）。 */
public class SealUsageRequest {

    private Long applicationId;

    private LocalDateTime usageTime;

    private Long operatorEmployeeId;

    private Long witnessEmployeeId;

    private Integer actualDocumentCount;

    /** SUCCESS/INCOMPLETE/FAILED/OTHER */
    private String usageResult;

    private String remark;

    /** 新上传临时用印附件文件ID */
    private Long usageFileId;

    /** 是否移除已有用印附件 */
    private Boolean removeUsageFile;

    /** 取消原因（独立取消动作） */
    private String reason;

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public LocalDateTime getUsageTime() { return usageTime; }
    public void setUsageTime(LocalDateTime usageTime) { this.usageTime = usageTime; }
    public Long getOperatorEmployeeId() { return operatorEmployeeId; }
    public void setOperatorEmployeeId(Long operatorEmployeeId) { this.operatorEmployeeId = operatorEmployeeId; }
    public Long getWitnessEmployeeId() { return witnessEmployeeId; }
    public void setWitnessEmployeeId(Long witnessEmployeeId) { this.witnessEmployeeId = witnessEmployeeId; }
    public Integer getActualDocumentCount() { return actualDocumentCount; }
    public void setActualDocumentCount(Integer actualDocumentCount) { this.actualDocumentCount = actualDocumentCount; }
    public String getUsageResult() { return usageResult; }
    public void setUsageResult(String usageResult) { this.usageResult = usageResult; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getUsageFileId() { return usageFileId; }
    public void setUsageFileId(Long usageFileId) { this.usageFileId = usageFileId; }
    public Boolean getRemoveUsageFile() { return removeUsageFile; }
    public void setRemoveUsageFile(Boolean removeUsageFile) { this.removeUsageFile = removeUsageFile; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
