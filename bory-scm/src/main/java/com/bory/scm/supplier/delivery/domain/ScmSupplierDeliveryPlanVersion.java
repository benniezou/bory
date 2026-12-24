package com.bory.scm.supplier.delivery.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_delivery_plan_version")
public class ScmSupplierDeliveryPlanVersion implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long planId;
    private Integer versionNo;
    private BigDecimal plannedQuantity;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate plannedDeliveryDate;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedDeliveryTime;
    private String sourceType;
    private String changeReason;
    private String versionSnapshot;
    private Integer snapshotSchemaVersion;
    private String snapshotDigest;
    private String versionStatus;
    private String submittedByType;
    private String submittedById;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt;
    private Long approvedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approvedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public BigDecimal getPlannedQuantity() { return plannedQuantity; }
    public void setPlannedQuantity(BigDecimal plannedQuantity) { this.plannedQuantity = plannedQuantity; }
    public LocalDate getPlannedDeliveryDate() { return plannedDeliveryDate; }
    public void setPlannedDeliveryDate(LocalDate plannedDeliveryDate) { this.plannedDeliveryDate = plannedDeliveryDate; }
    public LocalDateTime getPlannedDeliveryTime() { return plannedDeliveryTime; }
    public void setPlannedDeliveryTime(LocalDateTime plannedDeliveryTime) { this.plannedDeliveryTime = plannedDeliveryTime; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getVersionSnapshot() { return versionSnapshot; }
    public void setVersionSnapshot(String versionSnapshot) { this.versionSnapshot = versionSnapshot; }
    public Integer getSnapshotSchemaVersion() { return snapshotSchemaVersion; }
    public void setSnapshotSchemaVersion(Integer snapshotSchemaVersion) { this.snapshotSchemaVersion = snapshotSchemaVersion; }
    public String getSnapshotDigest() { return snapshotDigest; }
    public void setSnapshotDigest(String snapshotDigest) { this.snapshotDigest = snapshotDigest; }
    public String getVersionStatus() { return versionStatus; }
    public void setVersionStatus(String versionStatus) { this.versionStatus = versionStatus; }
    public String getSubmittedByType() { return submittedByType; }
    public void setSubmittedByType(String submittedByType) { this.submittedByType = submittedByType; }
    public String getSubmittedById() { return submittedById; }
    public void setSubmittedById(String submittedById) { this.submittedById = submittedById; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
