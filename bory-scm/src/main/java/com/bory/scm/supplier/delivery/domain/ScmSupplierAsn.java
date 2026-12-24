package com.bory.scm.supplier.delivery.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_asn")
public class ScmSupplierAsn implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String asnCode;
    private Long supplierId;
    private Long supplierOrderId;
    private Long supplierSiteId;
    private Long sourceId;
    private Long sourceSiteId;
    private Long receiveLocationId;
    private Integer appointmentRequired;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime shipmentDate;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime estimatedArrivalAt;
    private String logisticsCompany;
    private String vehicleNo;
    private String trackingNo;
    private String asnStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long currentVersionId;
    private String sourceSystem;
    private String sourceAsnId;
    private String sourceRequestId;
    private String submittedByType;
    private String submittedById;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime submittedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAsnCode() { return asnCode; }
    public void setAsnCode(String asnCode) { this.asnCode = asnCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getSupplierOrderId() { return supplierOrderId; }
    public void setSupplierOrderId(Long supplierOrderId) { this.supplierOrderId = supplierOrderId; }
    public Long getSupplierSiteId() { return supplierSiteId; }
    public void setSupplierSiteId(Long supplierSiteId) { this.supplierSiteId = supplierSiteId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public Long getReceiveLocationId() { return receiveLocationId; }
    public void setReceiveLocationId(Long receiveLocationId) { this.receiveLocationId = receiveLocationId; }
    public Integer getAppointmentRequired() { return appointmentRequired; }
    public void setAppointmentRequired(Integer appointmentRequired) { this.appointmentRequired = appointmentRequired; }
    public LocalDateTime getShipmentDate() { return shipmentDate; }
    public void setShipmentDate(LocalDateTime shipmentDate) { this.shipmentDate = shipmentDate; }
    public LocalDateTime getEstimatedArrivalAt() { return estimatedArrivalAt; }
    public void setEstimatedArrivalAt(LocalDateTime estimatedArrivalAt) { this.estimatedArrivalAt = estimatedArrivalAt; }
    public String getLogisticsCompany() { return logisticsCompany; }
    public void setLogisticsCompany(String logisticsCompany) { this.logisticsCompany = logisticsCompany; }
    public String getVehicleNo() { return vehicleNo; }
    public void setVehicleNo(String vehicleNo) { this.vehicleNo = vehicleNo; }
    public String getTrackingNo() { return trackingNo; }
    public void setTrackingNo(String trackingNo) { this.trackingNo = trackingNo; }
    public String getAsnStatus() { return asnStatus; }
    public void setAsnStatus(String asnStatus) { this.asnStatus = asnStatus; }
    public Long getCurrentVersionId() { return currentVersionId; }
    public void setCurrentVersionId(Long currentVersionId) { this.currentVersionId = currentVersionId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceAsnId() { return sourceAsnId; }
    public void setSourceAsnId(String sourceAsnId) { this.sourceAsnId = sourceAsnId; }
    public String getSourceRequestId() { return sourceRequestId; }
    public void setSourceRequestId(String sourceRequestId) { this.sourceRequestId = sourceRequestId; }
    public String getSubmittedByType() { return submittedByType; }
    public void setSubmittedByType(String submittedByType) { this.submittedByType = submittedByType; }
    public String getSubmittedById() { return submittedById; }
    public void setSubmittedById(String submittedById) { this.submittedById = submittedById; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
