package com.bory.scm.supplier.governance.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_reconciliation_detail")
public class ScmReconciliationDetail implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long taskId;
    private Integer executionNo;
    private String detailKey;
    private String businessType;
    private String businessId;
    private String sourceSystem;
    private String sourceReferenceId;
    private String targetSystem;
    private String targetReferenceId;
    private String comparisonStatus;
    private String sourceDigest;
    private String targetDigest;
    private String differenceSummary;
    private String processingStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String resolutionType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String resolutionRemark;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long resolvedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime resolvedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Integer getExecutionNo() { return executionNo; }
    public void setExecutionNo(Integer executionNo) { this.executionNo = executionNo; }
    public String getDetailKey() { return detailKey; }
    public void setDetailKey(String detailKey) { this.detailKey = detailKey; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceReferenceId() { return sourceReferenceId; }
    public void setSourceReferenceId(String sourceReferenceId) { this.sourceReferenceId = sourceReferenceId; }
    public String getTargetSystem() { return targetSystem; }
    public void setTargetSystem(String targetSystem) { this.targetSystem = targetSystem; }
    public String getTargetReferenceId() { return targetReferenceId; }
    public void setTargetReferenceId(String targetReferenceId) { this.targetReferenceId = targetReferenceId; }
    public String getComparisonStatus() { return comparisonStatus; }
    public void setComparisonStatus(String comparisonStatus) { this.comparisonStatus = comparisonStatus; }
    public String getSourceDigest() { return sourceDigest; }
    public void setSourceDigest(String sourceDigest) { this.sourceDigest = sourceDigest; }
    public String getTargetDigest() { return targetDigest; }
    public void setTargetDigest(String targetDigest) { this.targetDigest = targetDigest; }
    public String getDifferenceSummary() { return differenceSummary; }
    public void setDifferenceSummary(String differenceSummary) { this.differenceSummary = differenceSummary; }
    public String getProcessingStatus() { return processingStatus; }
    public void setProcessingStatus(String processingStatus) { this.processingStatus = processingStatus; }
    public String getResolutionType() { return resolutionType; }
    public void setResolutionType(String resolutionType) { this.resolutionType = resolutionType; }
    public String getResolutionRemark() { return resolutionRemark; }
    public void setResolutionRemark(String resolutionRemark) { this.resolutionRemark = resolutionRemark; }
    public Long getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(Long resolvedBy) { this.resolvedBy = resolvedBy; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
