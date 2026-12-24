package com.bory.scm.supplier.risk.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商采购影响明细（表 scm_supplier_purchase_impact_item）。
 */
@TableName("scm_supplier_purchase_impact_item")
public class ScmSupplierPurchaseImpactItem implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long purchaseImpactId;
    private String sourceOrderLineId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceOrderLineNo;
    private Long materialId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long supplyQualificationId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long qualificationVersionId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceSiteId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long receiveLocationId;
    private BigDecimal orderedQuantity;
    private BigDecimal deliveredQuantity;
    private BigDecimal receivedQuantity;
    private BigDecimal unfulfilledQuantity;
    private String impactStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String decisionReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime evaluatedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPurchaseImpactId() { return purchaseImpactId; }
    public void setPurchaseImpactId(Long purchaseImpactId) { this.purchaseImpactId = purchaseImpactId; }
    public String getSourceOrderLineId() { return sourceOrderLineId; }
    public void setSourceOrderLineId(String sourceOrderLineId) { this.sourceOrderLineId = sourceOrderLineId; }
    public String getSourceOrderLineNo() { return sourceOrderLineNo; }
    public void setSourceOrderLineNo(String sourceOrderLineNo) { this.sourceOrderLineNo = sourceOrderLineNo; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public Long getSupplyQualificationId() { return supplyQualificationId; }
    public void setSupplyQualificationId(Long supplyQualificationId) { this.supplyQualificationId = supplyQualificationId; }
    public Long getQualificationVersionId() { return qualificationVersionId; }
    public void setQualificationVersionId(Long qualificationVersionId) { this.qualificationVersionId = qualificationVersionId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public Long getReceiveLocationId() { return receiveLocationId; }
    public void setReceiveLocationId(Long receiveLocationId) { this.receiveLocationId = receiveLocationId; }
    public BigDecimal getOrderedQuantity() { return orderedQuantity; }
    public void setOrderedQuantity(BigDecimal orderedQuantity) { this.orderedQuantity = orderedQuantity; }
    public BigDecimal getDeliveredQuantity() { return deliveredQuantity; }
    public void setDeliveredQuantity(BigDecimal deliveredQuantity) { this.deliveredQuantity = deliveredQuantity; }
    public BigDecimal getReceivedQuantity() { return receivedQuantity; }
    public void setReceivedQuantity(BigDecimal receivedQuantity) { this.receivedQuantity = receivedQuantity; }
    public BigDecimal getUnfulfilledQuantity() { return unfulfilledQuantity; }
    public void setUnfulfilledQuantity(BigDecimal unfulfilledQuantity) { this.unfulfilledQuantity = unfulfilledQuantity; }
    public String getImpactStatus() { return impactStatus; }
    public void setImpactStatus(String impactStatus) { this.impactStatus = impactStatus; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public LocalDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(LocalDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
