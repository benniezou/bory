package com.bory.scm.supplier.improvement.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_improvement_plan")
public class ScmSupplierImprovementPlan implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String planCode;
    private Long supplierId;
    private String planName;
    private String improvementType;
    private String sourceType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceReferenceNo;
    private String priority;
    private String planStatus;
    private String planDescription;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String expectedResult;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long responsibleSupplierContactId;
    private Long internalOwnerId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime plannedStartAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedFinishAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime actualFinishAt;
    private Long createdBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPlanCode() { return planCode; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }
    public String getImprovementType() { return improvementType; }
    public void setImprovementType(String improvementType) { this.improvementType = improvementType; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public String getSourceReferenceNo() { return sourceReferenceNo; }
    public void setSourceReferenceNo(String sourceReferenceNo) { this.sourceReferenceNo = sourceReferenceNo; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getPlanStatus() { return planStatus; }
    public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
    public String getPlanDescription() { return planDescription; }
    public void setPlanDescription(String planDescription) { this.planDescription = planDescription; }
    public String getExpectedResult() { return expectedResult; }
    public void setExpectedResult(String expectedResult) { this.expectedResult = expectedResult; }
    public Long getResponsibleSupplierContactId() { return responsibleSupplierContactId; }
    public void setResponsibleSupplierContactId(Long responsibleSupplierContactId) { this.responsibleSupplierContactId = responsibleSupplierContactId; }
    public Long getInternalOwnerId() { return internalOwnerId; }
    public void setInternalOwnerId(Long internalOwnerId) { this.internalOwnerId = internalOwnerId; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedFinishAt() { return plannedFinishAt; }
    public void setPlannedFinishAt(LocalDateTime plannedFinishAt) { this.plannedFinishAt = plannedFinishAt; }
    public LocalDateTime getActualFinishAt() { return actualFinishAt; }
    public void setActualFinishAt(LocalDateTime actualFinishAt) { this.actualFinishAt = actualFinishAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
