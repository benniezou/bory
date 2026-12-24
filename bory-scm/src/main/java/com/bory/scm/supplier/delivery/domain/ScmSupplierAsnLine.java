package com.bory.scm.supplier.delivery.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_asn_line")
public class ScmSupplierAsnLine implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long asnId;
    private Integer lineNo;
    private Long orderLineId;
    private Long materialId;
    private String materialCodeSnapshot;
    private Long supplyQualificationId;
    private Long qualificationVersionId;
    private Long sourceId;
    private Long sourceSiteId;
    private Long supplierSiteId;
    private Long receiveLocationId;
    private String supplierBatchNo;
    private String manufacturerBatchNo;
    private BigDecimal shipmentQuantity;
    private String unitCode;
    private Integer packageCount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate productionDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expiryDate;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAsnId() { return asnId; }
    public void setAsnId(Long asnId) { this.asnId = asnId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getOrderLineId() { return orderLineId; }
    public void setOrderLineId(Long orderLineId) { this.orderLineId = orderLineId; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getMaterialCodeSnapshot() { return materialCodeSnapshot; }
    public void setMaterialCodeSnapshot(String materialCodeSnapshot) { this.materialCodeSnapshot = materialCodeSnapshot; }
    public Long getSupplyQualificationId() { return supplyQualificationId; }
    public void setSupplyQualificationId(Long supplyQualificationId) { this.supplyQualificationId = supplyQualificationId; }
    public Long getQualificationVersionId() { return qualificationVersionId; }
    public void setQualificationVersionId(Long qualificationVersionId) { this.qualificationVersionId = qualificationVersionId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public Long getSupplierSiteId() { return supplierSiteId; }
    public void setSupplierSiteId(Long supplierSiteId) { this.supplierSiteId = supplierSiteId; }
    public Long getReceiveLocationId() { return receiveLocationId; }
    public void setReceiveLocationId(Long receiveLocationId) { this.receiveLocationId = receiveLocationId; }
    public String getSupplierBatchNo() { return supplierBatchNo; }
    public void setSupplierBatchNo(String supplierBatchNo) { this.supplierBatchNo = supplierBatchNo; }
    public String getManufacturerBatchNo() { return manufacturerBatchNo; }
    public void setManufacturerBatchNo(String manufacturerBatchNo) { this.manufacturerBatchNo = manufacturerBatchNo; }
    public BigDecimal getShipmentQuantity() { return shipmentQuantity; }
    public void setShipmentQuantity(BigDecimal shipmentQuantity) { this.shipmentQuantity = shipmentQuantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public Integer getPackageCount() { return packageCount; }
    public void setPackageCount(Integer packageCount) { this.packageCount = packageCount; }
    public LocalDate getProductionDate() { return productionDate; }
    public void setProductionDate(LocalDate productionDate) { this.productionDate = productionDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
