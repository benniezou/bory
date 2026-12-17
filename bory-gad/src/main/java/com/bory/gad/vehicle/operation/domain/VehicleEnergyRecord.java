package com.bory.gad.vehicle.operation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆能源补给记录（表 gad_vehicle_energy_record，GAD-08 批次3B）。
 *
 * <p>状态机：DRAFT（草稿）→ CONFIRMED（已确认）→ REVERSED（已冲销，不可再改）；
 * 新建可直接落 CONFIRMED（默认）。同公司同来源下 external_transaction_no 唯一（非空时），
 * 同公司 energy_record_no 唯一。注意：该表无 version / updated_at 列。
 */
@TableName("gad_vehicle_energy_record")
public class VehicleEnergyRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("energy_record_no")
    private String energyRecordNo;

    @TableField("energy_type")
    private String energyType;

    @TableField("supply_at")
    private LocalDateTime supplyAt;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_name")
    private String supplierName;

    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("unit_code")
    private String unitCode;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("total_amount")
    private BigDecimal totalAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("mileage_reading")
    private BigDecimal mileageReading;

    @TableField("operating_hours")
    private BigDecimal operatingHours;

    @TableField("energy_card_no")
    private String energyCardNo;

    @TableField("external_transaction_no")
    private String externalTransactionNo;

    @TableField("source_type")
    private String sourceType;

    @TableField("record_status")
    private String recordStatus;

    @TableField("remark")
    private String remark;

    @TableField("recorded_by")
    private Long recordedBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getEnergyRecordNo() { return energyRecordNo; }
    public void setEnergyRecordNo(String energyRecordNo) { this.energyRecordNo = energyRecordNo; }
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
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
