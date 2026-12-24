package com.bory.gad.affair.seal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 实际用印记录（独立于申请状态，支持 PENDING/IN_PROGRESS/COMPLETED/CANCELLED）。 */
@TableName("gad_seal_usage_record")
public class SealUsageRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("usage_no")
    private String usageNo;

    @TableField("application_id")
    private Long applicationId;

    @TableField("seal_id")
    private Long sealId;

    @TableField("usage_time")
    private LocalDateTime usageTime;

    @TableField("operator_employee_id")
    private Long operatorEmployeeId;

    @TableField("witness_employee_id")
    private Long witnessEmployeeId;

    @TableField("actual_document_count")
    private Integer actualDocumentCount;

    @TableField("usage_result")
    private String usageResult;

    @TableField("usage_status")
    private String usageStatus;

    @TableField("usage_file_relation_id")
    private Long usageFileRelationId;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private Long usageFileId;

    @TableField(exist = false)
    private String usageCancelReason;

    @TableField(exist = false)
    private Boolean removeUsageFile;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsageNo() { return usageNo; }
    public void setUsageNo(String usageNo) { this.usageNo = usageNo; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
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
    public String getUsageStatus() { return usageStatus; }
    public void setUsageStatus(String usageStatus) { this.usageStatus = usageStatus; }
    public Long getUsageFileRelationId() { return usageFileRelationId; }
    public void setUsageFileRelationId(Long usageFileRelationId) { this.usageFileRelationId = usageFileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Long getUsageFileId() { return usageFileId; }
    public void setUsageFileId(Long usageFileId) { this.usageFileId = usageFileId; }
    public String getUsageCancelReason() { return usageCancelReason; }
    public void setUsageCancelReason(String usageCancelReason) { this.usageCancelReason = usageCancelReason; }
    public Boolean getRemoveUsageFile() { return removeUsageFile; }
    public void setRemoveUsageFile(Boolean removeUsageFile) { this.removeUsageFile = removeUsageFile; }
}
