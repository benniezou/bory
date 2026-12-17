package com.bory.gad.vehicle.cost.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 车辆维修保养单新增/修改请求。 */
public class VehicleMaintenanceUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    private String maintenanceType;

    private String maintenanceSource;

    private Long sourceRecordId;

    private String maintenanceTitle;

    private String problemDescription;

    private Long maintenanceVendorId;

    private String maintenanceVendorName;

    private LocalDateTime plannedStartAt;

    private LocalDateTime actualStartAt;

    private LocalDateTime actualEndAt;

    private BigDecimal mileageReading;

    private BigDecimal operatingHours;

    private BigDecimal maintenanceAmount;

    private String currencyCode;

    private Integer vehicleUnavailable;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getMaintenanceType() { return maintenanceType; }
    public void setMaintenanceType(String maintenanceType) { this.maintenanceType = maintenanceType; }
    public String getMaintenanceSource() { return maintenanceSource; }
    public void setMaintenanceSource(String maintenanceSource) { this.maintenanceSource = maintenanceSource; }
    public Long getSourceRecordId() { return sourceRecordId; }
    public void setSourceRecordId(Long sourceRecordId) { this.sourceRecordId = sourceRecordId; }
    public String getMaintenanceTitle() { return maintenanceTitle; }
    public void setMaintenanceTitle(String maintenanceTitle) { this.maintenanceTitle = maintenanceTitle; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public Long getMaintenanceVendorId() { return maintenanceVendorId; }
    public void setMaintenanceVendorId(Long maintenanceVendorId) { this.maintenanceVendorId = maintenanceVendorId; }
    public String getMaintenanceVendorName() { return maintenanceVendorName; }
    public void setMaintenanceVendorName(String maintenanceVendorName) { this.maintenanceVendorName = maintenanceVendorName; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
    public LocalDateTime getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(LocalDateTime actualEndAt) { this.actualEndAt = actualEndAt; }
    public BigDecimal getMileageReading() { return mileageReading; }
    public void setMileageReading(BigDecimal mileageReading) { this.mileageReading = mileageReading; }
    public BigDecimal getOperatingHours() { return operatingHours; }
    public void setOperatingHours(BigDecimal operatingHours) { this.operatingHours = operatingHours; }
    public BigDecimal getMaintenanceAmount() { return maintenanceAmount; }
    public void setMaintenanceAmount(BigDecimal maintenanceAmount) { this.maintenanceAmount = maintenanceAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getVehicleUnavailable() { return vehicleUnavailable; }
    public void setVehicleUnavailable(Integer vehicleUnavailable) { this.vehicleUnavailable = vehicleUnavailable; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
