package com.bory.gad.vehicle.operation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆计量记录（表 gad_vehicle_meter_record，GAD-08 批次3B）。
 *
 * <p>record_type：DEPARTURE/RETURN 由行程出车/收车联动生成；PERIODIC/MAINTENANCE/IMPORT/CORRECTION 手工登记。
 * 里程与运行小时单调不减（业务规则 09.5 #6）：非 CORRECTION 读数不得低于上一笔记录；
 * CORRECTION 必须填写 correction_reason 且复核人 confirmed_by 不得与登记人 recorded_by 相同。
 */
@TableName("gad_vehicle_meter_record")
public class VehicleMeterRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("trip_id")
    private Long tripId;

    @TableField("record_no")
    private String recordNo;

    @TableField("record_type")
    private String recordType;

    @TableField("recorded_at")
    private LocalDateTime recordedAt;

    @TableField("mileage_value")
    private BigDecimal mileageValue;

    @TableField("operating_hours_value")
    private BigDecimal operatingHoursValue;

    @TableField("mileage_delta")
    private BigDecimal mileageDelta;

    @TableField("operating_hours_delta")
    private BigDecimal operatingHoursDelta;

    @TableField("source_type")
    private String sourceType;

    @TableField("source_reference")
    private String sourceReference;

    @TableField("correction_reason")
    private String correctionReason;

    @TableField("recorded_by")
    private Long recordedBy;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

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
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public String getRecordNo() { return recordNo; }
    public void setRecordNo(String recordNo) { this.recordNo = recordNo; }
    public String getRecordType() { return recordType; }
    public void setRecordType(String recordType) { this.recordType = recordType; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
    public BigDecimal getMileageValue() { return mileageValue; }
    public void setMileageValue(BigDecimal mileageValue) { this.mileageValue = mileageValue; }
    public BigDecimal getOperatingHoursValue() { return operatingHoursValue; }
    public void setOperatingHoursValue(BigDecimal operatingHoursValue) { this.operatingHoursValue = operatingHoursValue; }
    public BigDecimal getMileageDelta() { return mileageDelta; }
    public void setMileageDelta(BigDecimal mileageDelta) { this.mileageDelta = mileageDelta; }
    public BigDecimal getOperatingHoursDelta() { return operatingHoursDelta; }
    public void setOperatingHoursDelta(BigDecimal operatingHoursDelta) { this.operatingHoursDelta = operatingHoursDelta; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceReference() { return sourceReference; }
    public void setSourceReference(String sourceReference) { this.sourceReference = sourceReference; }
    public String getCorrectionReason() { return correctionReason; }
    public void setCorrectionReason(String correctionReason) { this.correctionReason = correctionReason; }
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
