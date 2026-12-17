package com.bory.gad.vehicle.cost.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆维修保养单（表 gad_vehicle_maintenance，GAD-08 批次3C）。
 *
 * <p>状态机：REGISTERED（已登记）→ CONFIRMED（已确认）→ IN_PROGRESS（维修中）
 * → WAITING_ACCEPTANCE（待验收）→ COMPLETED（已完成）；
 * REGISTERED/CONFIRMED/IN_PROGRESS → CANCELLED。同公司下 maintenance_no 唯一。
 */
@TableName("gad_vehicle_maintenance")
public class VehicleMaintenance implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("maintenance_no")
    private String maintenanceNo;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("maintenance_type")
    private String maintenanceType;

    @TableField("maintenance_source")
    private String maintenanceSource;

    @TableField("source_record_id")
    private Long sourceRecordId;

    @TableField("maintenance_title")
    private String maintenanceTitle;

    @TableField("problem_description")
    private String problemDescription;

    @TableField("maintenance_vendor_id")
    private Long maintenanceVendorId;

    @TableField("maintenance_vendor_name")
    private String maintenanceVendorName;

    @TableField("planned_start_at")
    private LocalDateTime plannedStartAt;

    @TableField("actual_start_at")
    private LocalDateTime actualStartAt;

    @TableField("actual_end_at")
    private LocalDateTime actualEndAt;

    @TableField("mileage_reading")
    private BigDecimal mileageReading;

    @TableField("operating_hours")
    private BigDecimal operatingHours;

    @TableField("maintenance_amount")
    private BigDecimal maintenanceAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("maintenance_status")
    private String maintenanceStatus;

    @TableField("vehicle_unavailable")
    private Integer vehicleUnavailable;

    @TableField("accepted_by")
    private Long acceptedBy;

    @TableField("accepted_at")
    private LocalDateTime acceptedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getMaintenanceNo() { return maintenanceNo; }
    public void setMaintenanceNo(String maintenanceNo) { this.maintenanceNo = maintenanceNo; }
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
    public String getMaintenanceStatus() { return maintenanceStatus; }
    public void setMaintenanceStatus(String maintenanceStatus) { this.maintenanceStatus = maintenanceStatus; }
    public Integer getVehicleUnavailable() { return vehicleUnavailable; }
    public void setVehicleUnavailable(Integer vehicleUnavailable) { this.vehicleUnavailable = vehicleUnavailable; }
    public Long getAcceptedBy() { return acceptedBy; }
    public void setAcceptedBy(Long acceptedBy) { this.acceptedBy = acceptedBy; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(LocalDateTime acceptedAt) { this.acceptedAt = acceptedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
