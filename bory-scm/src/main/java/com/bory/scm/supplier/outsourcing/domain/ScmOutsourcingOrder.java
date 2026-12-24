package com.bory.scm.supplier.outsourcing.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_outsourcing_order")
public class ScmOutsourcingOrder implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String outsourcingCode;
    private String sourceSystem;
    private String sourceOrderId;
    private String sourceOrderCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceOrderLineId;
    private String sourceVersion;
    private Long supplierId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceSiteId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long materialId;
    private String outsourcingType;
    private BigDecimal plannedQuantity;
    private BigDecimal completedQuantitySnapshot;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime plannedStartAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime plannedFinishAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime actualFinishAt;
    private String collaborationStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime lastProgressAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOutsourcingCode() { return outsourcingCode; }
    public void setOutsourcingCode(String outsourcingCode) { this.outsourcingCode = outsourcingCode; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceOrderId() { return sourceOrderId; }
    public void setSourceOrderId(String sourceOrderId) { this.sourceOrderId = sourceOrderId; }
    public String getSourceOrderCode() { return sourceOrderCode; }
    public void setSourceOrderCode(String sourceOrderCode) { this.sourceOrderCode = sourceOrderCode; }
    public String getSourceOrderLineId() { return sourceOrderLineId; }
    public void setSourceOrderLineId(String sourceOrderLineId) { this.sourceOrderLineId = sourceOrderLineId; }
    public String getSourceVersion() { return sourceVersion; }
    public void setSourceVersion(String sourceVersion) { this.sourceVersion = sourceVersion; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getOutsourcingType() { return outsourcingType; }
    public void setOutsourcingType(String outsourcingType) { this.outsourcingType = outsourcingType; }
    public BigDecimal getPlannedQuantity() { return plannedQuantity; }
    public void setPlannedQuantity(BigDecimal plannedQuantity) { this.plannedQuantity = plannedQuantity; }
    public BigDecimal getCompletedQuantitySnapshot() { return completedQuantitySnapshot; }
    public void setCompletedQuantitySnapshot(BigDecimal completedQuantitySnapshot) { this.completedQuantitySnapshot = completedQuantitySnapshot; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedFinishAt() { return plannedFinishAt; }
    public void setPlannedFinishAt(LocalDateTime plannedFinishAt) { this.plannedFinishAt = plannedFinishAt; }
    public LocalDateTime getActualFinishAt() { return actualFinishAt; }
    public void setActualFinishAt(LocalDateTime actualFinishAt) { this.actualFinishAt = actualFinishAt; }
    public String getCollaborationStatus() { return collaborationStatus; }
    public void setCollaborationStatus(String collaborationStatus) { this.collaborationStatus = collaborationStatus; }
    public LocalDateTime getLastProgressAt() { return lastProgressAt; }
    public void setLastProgressAt(LocalDateTime lastProgressAt) { this.lastProgressAt = lastProgressAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
