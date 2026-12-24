package com.bory.scm.supplier.order.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_order_line")
public class ScmSupplierOrderLine implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long supplierOrderId;
    private String sourceOrderLineId;
    private String sourceOrderLineNo;
    private Long materialId;
    private String materialCodeSnapshot;
    private String materialNameSnapshot;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String specificationSnapshot;
    private String unitCode;
    private BigDecimal orderQuantity;
    private BigDecimal confirmedQuantity;
    private BigDecimal deliveredQuantity;
    private BigDecimal receivedQuantitySnapshot;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate requestedDeliveryDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate confirmedDeliveryDate;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceSiteId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long supplyQualificationId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long qualificationVersionId;
    private Long receiveLocationId;
    private String lineStatusSnapshot;
    private String sourceVersion;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSupplierOrderId() { return supplierOrderId; }
    public void setSupplierOrderId(Long supplierOrderId) { this.supplierOrderId = supplierOrderId; }
    public String getSourceOrderLineId() { return sourceOrderLineId; }
    public void setSourceOrderLineId(String sourceOrderLineId) { this.sourceOrderLineId = sourceOrderLineId; }
    public String getSourceOrderLineNo() { return sourceOrderLineNo; }
    public void setSourceOrderLineNo(String sourceOrderLineNo) { this.sourceOrderLineNo = sourceOrderLineNo; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getMaterialCodeSnapshot() { return materialCodeSnapshot; }
    public void setMaterialCodeSnapshot(String materialCodeSnapshot) { this.materialCodeSnapshot = materialCodeSnapshot; }
    public String getMaterialNameSnapshot() { return materialNameSnapshot; }
    public void setMaterialNameSnapshot(String materialNameSnapshot) { this.materialNameSnapshot = materialNameSnapshot; }
    public String getSpecificationSnapshot() { return specificationSnapshot; }
    public void setSpecificationSnapshot(String specificationSnapshot) { this.specificationSnapshot = specificationSnapshot; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getOrderQuantity() { return orderQuantity; }
    public void setOrderQuantity(BigDecimal orderQuantity) { this.orderQuantity = orderQuantity; }
    public BigDecimal getConfirmedQuantity() { return confirmedQuantity; }
    public void setConfirmedQuantity(BigDecimal confirmedQuantity) { this.confirmedQuantity = confirmedQuantity; }
    public BigDecimal getDeliveredQuantity() { return deliveredQuantity; }
    public void setDeliveredQuantity(BigDecimal deliveredQuantity) { this.deliveredQuantity = deliveredQuantity; }
    public BigDecimal getReceivedQuantitySnapshot() { return receivedQuantitySnapshot; }
    public void setReceivedQuantitySnapshot(BigDecimal receivedQuantitySnapshot) { this.receivedQuantitySnapshot = receivedQuantitySnapshot; }
    public LocalDate getRequestedDeliveryDate() { return requestedDeliveryDate; }
    public void setRequestedDeliveryDate(LocalDate requestedDeliveryDate) { this.requestedDeliveryDate = requestedDeliveryDate; }
    public LocalDate getConfirmedDeliveryDate() { return confirmedDeliveryDate; }
    public void setConfirmedDeliveryDate(LocalDate confirmedDeliveryDate) { this.confirmedDeliveryDate = confirmedDeliveryDate; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public Long getSupplyQualificationId() { return supplyQualificationId; }
    public void setSupplyQualificationId(Long supplyQualificationId) { this.supplyQualificationId = supplyQualificationId; }
    public Long getQualificationVersionId() { return qualificationVersionId; }
    public void setQualificationVersionId(Long qualificationVersionId) { this.qualificationVersionId = qualificationVersionId; }
    public Long getReceiveLocationId() { return receiveLocationId; }
    public void setReceiveLocationId(Long receiveLocationId) { this.receiveLocationId = receiveLocationId; }
    public String getLineStatusSnapshot() { return lineStatusSnapshot; }
    public void setLineStatusSnapshot(String lineStatusSnapshot) { this.lineStatusSnapshot = lineStatusSnapshot; }
    public String getSourceVersion() { return sourceVersion; }
    public void setSourceVersion(String sourceVersion) { this.sourceVersion = sourceVersion; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
