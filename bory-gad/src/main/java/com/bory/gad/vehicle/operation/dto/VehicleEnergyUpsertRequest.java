package com.bory.gad.vehicle.operation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 车辆能源补给记录新增/修改请求。 */
public class VehicleEnergyUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    private String energyType;

    private LocalDateTime supplyAt;

    private Long supplierId;

    private String supplierName;

    private BigDecimal quantity;

    private String unitCode;

    private BigDecimal unitPrice;

    private BigDecimal totalAmount;

    private String currencyCode;

    private BigDecimal mileageReading;

    private BigDecimal operatingHours;

    private String energyCardNo;

    private String externalTransactionNo;

    private String sourceType;

    /** 新建可指定 DRAFT / CONFIRMED，缺省 CONFIRMED */
    private String recordStatus;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getEnergyType() { return energyType; }
    public void setEnergyType(String energyType) { this.energyType = energyType; }
    public LocalDateTime getSupplyAt() { return supplyAt; }
    public void setSupplyAt(LocalDateTime supplyAt) { this.supplyAt = supplyAt; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getMileageReading() { return mileageReading; }
    public void setMileageReading(BigDecimal mileageReading) { this.mileageReading = mileageReading; }
    public BigDecimal getOperatingHours() { return operatingHours; }
    public void setOperatingHours(BigDecimal operatingHours) { this.operatingHours = operatingHours; }
    public String getEnergyCardNo() { return energyCardNo; }
    public void setEnergyCardNo(String energyCardNo) { this.energyCardNo = energyCardNo; }
    public String getExternalTransactionNo() { return externalTransactionNo; }
    public void setExternalTransactionNo(String externalTransactionNo) { this.externalTransactionNo = externalTransactionNo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getRecordStatus() { return recordStatus; }
    public void setRecordStatus(String recordStatus) { this.recordStatus = recordStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
